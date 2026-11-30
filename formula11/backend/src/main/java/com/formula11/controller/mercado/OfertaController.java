package com.formula11.controller.mercado;

import com.formula11.dto.mercado.AceptarOfertaRequest;
import com.formula11.dto.mercado.OfertaRequest;
import com.formula11.dto.mercado.OfertaResponse;
import com.formula11.dto.mercado.OfertasPageResponse;
import com.formula11.dto.mercado.OperacionResponse;
import com.formula11.model.mercado.Oferta;
import com.formula11.service.mercado.OfertaService;
import com.formula11.service.usuarios.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Mercado P2P (feature 019): ofertas de compra y de venta de tokens entre usuarios. */
@RestController
@Validated
@RequestMapping("/api/ofertas")
public class OfertaController {
    private final OfertaService ofertaService;
    private final UsuarioService usuarioService;

    public OfertaController(OfertaService ofertaService, UsuarioService usuarioService) {
        this.ofertaService = ofertaService;
        this.usuarioService = usuarioService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Publica una oferta de compra o de venta",
            description = "Reserva el importe (compra) o los tokens (venta) del usuario autenticado. El precio tiene que "
                    + "estar entre el 50% y el 150% de la cotización vigente del jugador.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "201", description = "Oferta publicada")
    @ApiResponse(responseCode = "400", description = "Solicitud inválida")
    @ApiResponse(responseCode = "401", description = "Autenticación requerida")
    @ApiResponse(responseCode = "403", description = "El superusuario no puede operar en el mercado")
    @ApiResponse(responseCode = "404", description = "Jugador inexistente")
    @ApiResponse(responseCode = "422", description = "Saldo o tokens disponibles insuficientes, o precio fuera de la banda")
    public OfertaResponse publicar(@Valid @RequestBody OfertaRequest request, Authentication authentication) {
        Long usuarioId = usuarioId(authentication);
        Oferta oferta = ofertaService.publicar(usuarioId, request.jugadorId(), Oferta.Tipo.valueOf(request.tipo()),
                request.cantidad(), request.precioUnitario());
        return OfertaResponse.from(oferta, usuarioId);
    }

    @GetMapping
    @Operation(summary = "Lista las ofertas abiertas",
            description = "Ofertas abiertas de todos los usuarios. Con tipo, ordenadas por mejor precio; sin tipo, de la "
                    + "más nueva a la más vieja.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Página de ofertas abiertas")
    @ApiResponse(responseCode = "400", description = "Filtros o parámetros de paginación inválidos")
    @ApiResponse(responseCode = "401", description = "Autenticación requerida")
    public OfertasPageResponse listarAbiertas(
            @RequestParam(required = false) @Positive Long jugadorId,
            @RequestParam(required = false) Oferta.Tipo tipo,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        Long usuarioId = usuarioId(authentication);
        return OfertasPageResponse.from(ofertaService.listarAbiertas(jugadorId, tipo, page, size), usuarioId);
    }

    @GetMapping("/mias")
    @Operation(summary = "Lista las ofertas del usuario autenticado",
            description = "Ofertas propias en cualquier estado, de la más nueva a la más vieja.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Página de ofertas propias")
    @ApiResponse(responseCode = "400", description = "Filtros o parámetros de paginación inválidos")
    @ApiResponse(responseCode = "401", description = "Autenticación requerida")
    @ApiResponse(responseCode = "403", description = "El superusuario no puede operar en el mercado")
    public OfertasPageResponse listarPropias(
            @RequestParam(required = false) Oferta.Estado estado,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        Long usuarioId = usuarioId(authentication);
        return OfertasPageResponse.from(ofertaService.listarPropias(usuarioId, estado, page, size), usuarioId);
    }

    @PostMapping("/{ofertaId}/aceptar")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Acepta una oferta abierta",
            description = "Si la oferta es de compra, el usuario autenticado vende; si es de venta, compra. Se puede "
                    + "aceptar una parte. Se opera al precio de la oferta.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "201", description = "Operación realizada")
    @ApiResponse(responseCode = "400", description = "Solicitud inválida")
    @ApiResponse(responseCode = "401", description = "Autenticación requerida")
    @ApiResponse(responseCode = "403", description = "El superusuario no puede operar en el mercado")
    @ApiResponse(responseCode = "404", description = "Oferta inexistente")
    @ApiResponse(responseCode = "409", description = "La oferta ya no está abierta o no tiene esa cantidad pendiente")
    @ApiResponse(responseCode = "422", description = "Oferta propia, o saldo o tokens disponibles insuficientes")
    public OperacionResponse aceptar(@PathVariable Long ofertaId, @Valid @RequestBody AceptarOfertaRequest request,
                                     Authentication authentication) {
        return OperacionResponse.from(ofertaService.aceptar(usuarioId(authentication), ofertaId, request.cantidad()));
    }

    @DeleteMapping("/{ofertaId}")
    @Operation(summary = "Cancela una oferta propia abierta", description = "Libera lo reservado que seguía pendiente.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Oferta cancelada")
    @ApiResponse(responseCode = "401", description = "Autenticación requerida")
    @ApiResponse(responseCode = "403", description = "La oferta es de otro usuario, o quien la cancela es el superusuario")
    @ApiResponse(responseCode = "404", description = "Oferta inexistente")
    @ApiResponse(responseCode = "409", description = "La oferta ya está completada o cancelada")
    public OfertaResponse cancelar(@PathVariable Long ofertaId, Authentication authentication) {
        Long usuarioId = usuarioId(authentication);
        return OfertaResponse.from(ofertaService.cancelar(usuarioId, ofertaId), usuarioId);
    }

    private Long usuarioId(Authentication authentication) {
        return usuarioService.obtenerIdPorEmail(authentication.getName());
    }
}
