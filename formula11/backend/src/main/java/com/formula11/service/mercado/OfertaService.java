package com.formula11.service.mercado;

import com.formula11.config.CorrelationIdFilter;
import com.formula11.exception.ConflictoMercadoException;
import com.formula11.exception.OfertaAjenaException;
import com.formula11.exception.OperacionNoValidaException;
import com.formula11.exception.RecursoNoEncontradoException;
import com.formula11.exception.SuperusuarioNoOperaException;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.mercado.AuditoriaMercado;
import com.formula11.model.mercado.Cuenta;
import com.formula11.model.mercado.Oferta;
import com.formula11.model.mercado.Tenencia;
import com.formula11.model.mercado.Transaccion;
import com.formula11.model.mercado.PrecioOperacion;
import com.formula11.model.usuarios.Usuario;
import com.formula11.observabilidad.MetricasNegocio;
import com.formula11.observabilidad.TipoOperacionMercado;
import com.formula11.persistence.jugadores.JugadorRepository;
import com.formula11.persistence.mercado.AuditoriaMercadoRepository;
import com.formula11.persistence.mercado.CuentaRepository;
import com.formula11.persistence.mercado.OfertaRepository;
import com.formula11.persistence.mercado.TenenciaRepository;
import com.formula11.persistence.mercado.TransaccionRepository;
import com.formula11.persistence.usuarios.UsuarioRepository;
import com.formula11.service.cotizaciones.CotizacionVigentePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

/**
 * Mercado P2P (feature 019): publicar, aceptar y cancelar ofertas de tokens entre usuarios, y listarlas.
 *
 * <p>Las tres operaciones que cambian datos son métodos reutilizables (constitución, sección 10). Toman los locks
 * siempre en el mismo orden: la oferta, después las cuentas por id de usuario y después las tenencias por id de
 * usuario (research R4). Nunca bloquean filas del superusuario.</p>
 */
@Service
public class OfertaService {
    private static final Logger log = LoggerFactory.getLogger(OfertaService.class);
    private static final String JUGADOR_NO_EXISTE = "El jugador no existe";
    private static final String OFERTA_NO_EXISTE = "La oferta no existe";
    private static final String OFERTA_CERRADA = "La oferta ya no está abierta";

    private final UsuarioRepository usuarioRepository;
    private final JugadorRepository jugadorRepository;
    private final CuentaRepository cuentaRepository;
    private final TenenciaRepository tenenciaRepository;
    private final TransaccionRepository transaccionRepository;
    private final AuditoriaMercadoRepository auditoriaRepository;
    private final OfertaRepository ofertaRepository;
    private final CotizacionVigentePort cotizacionPort;
    private final MetricasNegocio metricasNegocio;
    private final Clock clock;

    public OfertaService(UsuarioRepository usuarioRepository, JugadorRepository jugadorRepository,
                         CuentaRepository cuentaRepository, TenenciaRepository tenenciaRepository,
                         TransaccionRepository transaccionRepository, AuditoriaMercadoRepository auditoriaRepository,
                         OfertaRepository ofertaRepository, CotizacionVigentePort cotizacionPort,
                         MetricasNegocio metricasNegocio, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.jugadorRepository = jugadorRepository;
        this.cuentaRepository = cuentaRepository;
        this.tenenciaRepository = tenenciaRepository;
        this.transaccionRepository = transaccionRepository;
        this.auditoriaRepository = auditoriaRepository;
        this.ofertaRepository = ofertaRepository;
        this.cotizacionPort = cotizacionPort;
        this.metricasNegocio = metricasNegocio;
        this.clock = clock;
    }

    /**
     * Publica una oferta y reserva lo que compromete: el importe total si es de compra, los tokens si es de venta.
     * El precio tiene que estar dentro de la banda de la cotización vigente.
     */
    @Transactional
    public Oferta publicar(Long usuarioId, Long jugadorId, Oferta.Tipo tipo, int cantidad, BigDecimal precioUnitario) {
        validarCantidad(cantidad);
        if (tipo == null) throw new IllegalArgumentException("El tipo de oferta es obligatorio");
        if (precioUnitario == null || precioUnitario.signum() <= 0) {
            throw new IllegalArgumentException("El precio unitario debe ser positivo");
        }
        Usuario usuario = usuarioQueOpera(usuarioId);
        Jugador jugador = jugadorRepository.findById(jugadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException(JUGADOR_NO_EXISTE));
        Instant fecha = Instant.now(clock);
        validarBandaDePrecio(precioUnitario, cotizacionPort.vigente(jugador, fecha).precio());

        Oferta oferta = new Oferta(usuario, jugador, tipo, cantidad, precioUnitario, fecha);
        if (tipo == Oferta.Tipo.COMPRA) {
            reservarSaldo(usuarioId, oferta.importe(cantidad));
        } else {
            reservarTokens(usuarioId, jugadorId, cantidad);
        }
        Oferta guardada = ofertaRepository.save(oferta);
        log.info("p2p_oferta_publicada ofertaId={} tipo={} usuarioId={} jugadorId={} cantidad={} precio={} correlationId={}",
                guardada.getId(), tipo, usuarioId, jugadorId, cantidad, guardada.getPrecioUnitario().toPlainString(),
                MDC.get(CorrelationIdFilter.MDC_KEY));
        return guardada;
    }

    /**
     * Acepta una oferta, entera o una parte, al precio de la oferta. Si la oferta es de compra, quien acepta vende;
     * si es de venta, compra. Registra una transacción y una auditoría por cada usuario y devuelve las de quien acepta.
     */
    @Transactional
    public ResultadoOperacion aceptar(Long usuarioId, Long ofertaId, int cantidad) {
        validarCantidad(cantidad);
        Usuario aceptante = usuarioQueOpera(usuarioId);
        Oferta oferta = ofertaRepository.findByIdForUpdate(ofertaId)
                .orElseThrow(() -> new RecursoNoEncontradoException(OFERTA_NO_EXISTE));
        validarAceptable(oferta, usuarioId, cantidad);

        boolean ofertaDeCompra = oferta.getTipo() == Oferta.Tipo.COMPRA;
        Participantes partes = ofertaDeCompra
                ? new Participantes(oferta.getUsuario(), aceptante)
                : new Participantes(aceptante, oferta.getUsuario());
        Jugador jugador = oferta.getJugador();
        Cuentas cuentas = bloquearCuentas(partes);
        Tenencias tenencias = bloquearTenencias(partes, jugador, oferta.getPrecioUnitario());
        BigDecimal importe = oferta.importe(cantidad);
        validarDisponibleDeQuienAcepta(ofertaDeCompra, cuentas, tenencias, cantidad, importe);

        String antesComprador = snapshot(cuentas.comprador(), tenencias.comprador(), oferta);
        String antesVendedor = snapshot(cuentas.vendedor(), tenencias.vendedor(), oferta);
        Instant fecha = Instant.now(clock);
        oferta.aceptar(cantidad, fecha);
        transferir(ofertaDeCompra, cuentas, tenencias, cantidad, importe, oferta.getPrecioUnitario());
        tenenciaRepository.save(tenencias.comprador());
        tenenciaRepository.save(tenencias.vendedor());

        PrecioOperacion precio = PrecioOperacion.deOferta(oferta.getPrecioUnitario(), oferta.getId());
        Transaccion compra = transaccionRepository.save(new Transaccion(Transaccion.Tipo.COMPRA, partes.comprador(),
                jugador, cantidad, precio, partes.vendedor(), fecha));
        Transaccion venta = transaccionRepository.save(new Transaccion(Transaccion.Tipo.VENTA, partes.vendedor(),
                jugador, cantidad, precio, partes.comprador(), fecha));
        auditoriaRepository.save(new AuditoriaMercado(aceptante, compra, antesComprador,
                snapshot(cuentas.comprador(), tenencias.comprador(), oferta), fecha));
        auditoriaRepository.save(new AuditoriaMercado(aceptante, venta, antesVendedor,
                snapshot(cuentas.vendedor(), tenencias.vendedor(), oferta), fecha));
        metricasNegocio.registrarOperacionMercado(TipoOperacionMercado.P2P);
        log.info("p2p_oferta_aceptada ofertaId={} aceptanteId={} compradorId={} vendedorId={} jugadorId={} cantidad={} "
                        + "pendiente={} correlationId={}",
                oferta.getId(), usuarioId, partes.comprador().getId(), partes.vendedor().getId(), jugador.getId(),
                cantidad, oferta.getCantidadPendiente(), MDC.get(CorrelationIdFilter.MDC_KEY));

        return ofertaDeCompra
                ? new ResultadoOperacion(venta, cuentas.vendedor().getSaldo())
                : new ResultadoOperacion(compra, cuentas.comprador().getSaldo());
    }

    /** Cancela una oferta propia abierta y libera lo reservado que seguía pendiente. */
    @Transactional
    public Oferta cancelar(Long usuarioId, Long ofertaId) {
        usuarioQueOpera(usuarioId);
        Oferta oferta = ofertaRepository.findByIdForUpdate(ofertaId)
                .orElseThrow(() -> new RecursoNoEncontradoException(OFERTA_NO_EXISTE));
        if (!oferta.esDe(usuarioId)) throw new OfertaAjenaException();
        if (!oferta.estaAbierta()) throw new ConflictoMercadoException(OFERTA_CERRADA);

        int pendiente = oferta.getCantidadPendiente();
        if (oferta.getTipo() == Oferta.Tipo.COMPRA) {
            cuentaBloqueada(usuarioId).liberar(oferta.importePendiente());
        } else {
            Tenencia tenencia = tenenciaRepository.findByUsuarioIdAndJugadorIdForUpdate(usuarioId, oferta.getJugador().getId())
                    .orElseThrow(() -> new IllegalStateException("La tenencia reservada de la oferta no existe"));
            tenencia.liberar(pendiente);
            tenenciaRepository.save(tenencia);
        }
        oferta.cancelar(Instant.now(clock));
        log.info("p2p_oferta_cancelada ofertaId={} usuarioId={} liberado={} correlationId={}",
                oferta.getId(), usuarioId, pendiente, MDC.get(CorrelationIdFilter.MDC_KEY));
        return oferta;
    }

    /**
     * Ofertas abiertas de todos los usuarios. Con tipo, ordenadas por mejor precio (venta: más barata primero; compra:
     * más cara primero) y, a igual precio, la más antigua primero. Sin tipo, de la más nueva a la más vieja.
     */
    @Transactional(readOnly = true)
    public PaginaOfertas listarAbiertas(Long jugadorId, Oferta.Tipo tipo, int page, int size) {
        Page<Oferta> pagina = ofertaRepository.buscarAbiertas(jugadorId, tipo, PageRequest.of(page, size, ordenMercado(tipo)));
        return pagina(pagina);
    }

    /** Ofertas del usuario en cualquier estado (o en el pedido), de la más nueva a la más vieja. */
    @Transactional(readOnly = true)
    public PaginaOfertas listarPropias(Long usuarioId, Oferta.Estado estado, int page, int size) {
        usuarioQueOpera(usuarioId);
        Sort orden = Sort.by(Sort.Order.desc("fechaCreacion"), Sort.Order.desc("id"));
        return pagina(ofertaRepository.buscarDeUsuario(usuarioId, estado, PageRequest.of(page, size, orden)));
    }

    private static Sort ordenMercado(Oferta.Tipo tipo) {
        if (tipo == Oferta.Tipo.VENTA) return Sort.by(Sort.Order.asc("precioUnitario"), Sort.Order.asc("id"));
        if (tipo == Oferta.Tipo.COMPRA) return Sort.by(Sort.Order.desc("precioUnitario"), Sort.Order.asc("id"));
        return Sort.by(Sort.Order.desc("fechaCreacion"), Sort.Order.desc("id"));
    }

    private static PaginaOfertas pagina(Page<Oferta> pagina) {
        return new PaginaOfertas(pagina.getContent(), pagina.getNumber(), pagina.getSize(),
                pagina.getTotalElements(), pagina.getTotalPages());
    }

    private Usuario usuarioQueOpera(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe"));
        if (usuario.esSuperusuario()) throw new SuperusuarioNoOperaException();
        return usuario;
    }

    private static void validarCantidad(int cantidad) {
        if (cantidad < 1 || cantidad > Oferta.CANTIDAD_MAXIMA) {
            throw new IllegalArgumentException("La cantidad debe estar entre 1 y " + Oferta.CANTIDAD_MAXIMA);
        }
    }

    private static void validarBandaDePrecio(BigDecimal precio, BigDecimal referencia) {
        if (!Oferta.precioEnBanda(precio, referencia)) {
            throw new OperacionNoValidaException("El precio tiene que estar entre "
                    + Oferta.precioMinimo(referencia).toPlainString() + " y " + Oferta.precioMaximo(referencia).toPlainString()
                    + " créditos (±50% de la cotización vigente)");
        }
    }

    private static void validarAceptable(Oferta oferta, Long usuarioId, int cantidad) {
        if (oferta.esDe(usuarioId)) throw new OperacionNoValidaException("El usuario no puede aceptar su propia oferta");
        if (!oferta.estaAbierta()) throw new ConflictoMercadoException(OFERTA_CERRADA);
        if (cantidad > oferta.getCantidadPendiente()) {
            throw new ConflictoMercadoException("La oferta solo tiene " + oferta.getCantidadPendiente() + " tokens pendientes");
        }
    }

    private void reservarSaldo(Long usuarioId, BigDecimal importe) {
        Cuenta cuenta = cuentaBloqueada(usuarioId);
        if (cuenta.getSaldoDisponible().compareTo(importe) < 0) {
            throw new OperacionNoValidaException("El usuario no tiene saldo disponible suficiente: la oferta reserva "
                    + importe.toPlainString() + " créditos");
        }
        cuenta.reservar(importe);
    }

    private void reservarTokens(Long usuarioId, Long jugadorId, int cantidad) {
        Tenencia tenencia = tenenciaRepository.findByUsuarioIdAndJugadorIdForUpdate(usuarioId, jugadorId)
                .filter(t -> t.getDisponible() >= cantidad)
                .orElseThrow(() -> new OperacionNoValidaException("El usuario no tiene esa cantidad de tokens disponibles del jugador"));
        tenencia.reservar(cantidad);
        tenenciaRepository.save(tenencia);
    }

    private Cuenta cuentaBloqueada(Long usuarioId) {
        return cuentaRepository.findByUsuarioIdForUpdate(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La cuenta del usuario no existe"));
    }

    /** Bloquea las dos cuentas en orden de id de usuario, para que dos aceptaciones cruzadas no se esperen en círculo. */
    private Cuentas bloquearCuentas(Participantes partes) {
        boolean compradorPrimero = partes.comprador().getId() < partes.vendedor().getId();
        Cuenta primera = cuentaBloqueada(compradorPrimero ? partes.comprador().getId() : partes.vendedor().getId());
        Cuenta segunda = cuentaBloqueada(compradorPrimero ? partes.vendedor().getId() : partes.comprador().getId());
        return compradorPrimero ? new Cuentas(primera, segunda) : new Cuentas(segunda, primera);
    }

    /** Bloquea las dos tenencias en orden de id de usuario. Si el comprador no tenía tokens del jugador, la crea. */
    private Tenencias bloquearTenencias(Participantes partes, Jugador jugador, BigDecimal precio) {
        Long compradorId = partes.comprador().getId();
        Long vendedorId = partes.vendedor().getId();
        Tenencia comprador;
        Tenencia vendedor;
        if (compradorId < vendedorId) {
            comprador = tenenciaDeComprador(partes.comprador(), jugador, precio);
            vendedor = tenenciaDeVendedor(vendedorId, jugador.getId());
        } else {
            vendedor = tenenciaDeVendedor(vendedorId, jugador.getId());
            comprador = tenenciaDeComprador(partes.comprador(), jugador, precio);
        }
        return new Tenencias(comprador, vendedor);
    }

    private Tenencia tenenciaDeComprador(Usuario comprador, Jugador jugador, BigDecimal precio) {
        return tenenciaRepository.findByUsuarioIdAndJugadorIdForUpdate(comprador.getId(), jugador.getId())
                .orElseGet(() -> new Tenencia(comprador, jugador, 0, precio));
    }

    private Tenencia tenenciaDeVendedor(Long vendedorId, Long jugadorId) {
        return tenenciaRepository.findByUsuarioIdAndJugadorIdForUpdate(vendedorId, jugadorId)
                .orElseThrow(() -> new OperacionNoValidaException("El usuario no tiene esa cantidad de tokens disponibles del jugador"));
    }

    /** Lo del publicador está reservado; lo de quien acepta tiene que estar disponible. */
    private static void validarDisponibleDeQuienAcepta(boolean ofertaDeCompra, Cuentas cuentas, Tenencias tenencias,
                                                       int cantidad, BigDecimal importe) {
        if (ofertaDeCompra && tenencias.vendedor().getDisponible() < cantidad) {
            throw new OperacionNoValidaException("El usuario no tiene esa cantidad de tokens disponibles del jugador");
        }
        if (!ofertaDeCompra && cuentas.comprador().getSaldoDisponible().compareTo(importe) < 0) {
            throw new OperacionNoValidaException("El usuario no tiene saldo disponible suficiente");
        }
    }

    private static void transferir(boolean ofertaDeCompra, Cuentas cuentas, Tenencias tenencias, int cantidad,
                                   BigDecimal importe, BigDecimal precio) {
        if (ofertaDeCompra) {
            cuentas.comprador().debitarReservado(importe);
            tenencias.vendedor().vender(cantidad);
        } else {
            cuentas.comprador().debitar(importe);
            tenencias.vendedor().entregarReservados(cantidad);
        }
        cuentas.vendedor().acreditar(importe);
        tenencias.comprador().comprar(cantidad, precio);
    }

    /** Estado de un usuario y de la oferta, para la auditoría de su transacción (research R3). */
    private static String snapshot(Cuenta cuenta, Tenencia tenencia, Oferta oferta) {
        return "{\"saldoUsuario\":" + cuenta.getSaldo().toPlainString()
                + ",\"saldoReservadoUsuario\":" + cuenta.getSaldoReservado().toPlainString()
                + ",\"tokensUsuario\":" + tenencia.getCantidad()
                + ",\"tokensReservadosUsuario\":" + tenencia.getCantidadReservada()
                + ",\"ofertaId\":" + oferta.getId()
                + ",\"pendienteOferta\":" + oferta.getCantidadPendiente() + "}";
    }

    private record Participantes(Usuario comprador, Usuario vendedor) { }

    private record Cuentas(Cuenta comprador, Cuenta vendedor) { }

    private record Tenencias(Tenencia comprador, Tenencia vendedor) { }
}
