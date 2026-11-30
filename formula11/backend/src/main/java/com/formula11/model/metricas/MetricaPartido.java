package com.formula11.model.metricas;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import com.formula11.model.jugadores.Jugador;

@Entity
@Table(name = "metrica_partido")
public class MetricaPartido {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "metrica_partido_seq")
    @SequenceGenerator(name = "metrica_partido_seq", sequenceName = "metrica_partido_seq", allocationSize = 50)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "jugador_id", nullable = false)
    private Jugador jugador;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partido_externo_id")
    private PartidoExterno partidoExterno;
    @Column(name = "fecha_partido", nullable = false)
    private LocalDate fechaPartido;
    private Integer minutos;
    private Boolean titular;
    private int goles;
    private int asistencias;
    private int tiros;
    @Column(name = "pases_clave")
    private int pasesClave;
    private int regates;
    private int entradas;
    private int intercepciones;
    private int amarillas;
    private int rojas;
    private int atajadas;
    @Column(name = "goles_recibidos")
    private int golesRecibidos;
    @Column(name = "valla_invicta")
    private int vallaInvicta;
    private BigDecimal rating;
    private String fuente;

    protected MetricaPartido() {}

    private MetricaPartido(Builder builder) {
        this.jugador = builder.jugador;
        this.fechaPartido = builder.fechaPartido;
        this.minutos = builder.minutos;
        this.titular = builder.titular;
        this.goles = builder.goles;
        this.asistencias = builder.asistencias;
        this.tiros = builder.tiros;
        this.pasesClave = builder.pasesClave;
        this.regates = builder.regates;
        this.entradas = builder.entradas;
        this.intercepciones = builder.intercepciones;
        this.amarillas = builder.amarillas;
        this.rojas = builder.rojas;
        this.atajadas = builder.atajadas;
        this.golesRecibidos = builder.golesRecibidos;
        this.vallaInvicta = builder.vallaInvicta;
        this.rating = builder.rating;
        this.fuente = builder.fuente;
    }

    /** Arma la métrica de un jugador en un partido; las estadísticas que no se indiquen quedan en cero. */
    public static Builder builder(Jugador jugador, LocalDate fechaPartido) {
        return new Builder(jugador, fechaPartido);
    }

    public static final class Builder {
        private final Jugador jugador;
        private final LocalDate fechaPartido;
        private Integer minutos;
        private Boolean titular;
        private int goles;
        private int asistencias;
        private int tiros;
        private int pasesClave;
        private int regates;
        private int entradas;
        private int intercepciones;
        private int amarillas;
        private int rojas;
        private int atajadas;
        private int golesRecibidos;
        private int vallaInvicta;
        private BigDecimal rating;
        private String fuente;

        private Builder(Jugador jugador, LocalDate fechaPartido) {
            this.jugador = jugador;
            this.fechaPartido = fechaPartido;
        }

        public Builder minutos(Integer minutos) { this.minutos = minutos; return this; }
        public Builder titular(Boolean titular) { this.titular = titular; return this; }
        public Builder goles(int goles) { this.goles = goles; return this; }
        public Builder asistencias(int asistencias) { this.asistencias = asistencias; return this; }
        public Builder tiros(int tiros) { this.tiros = tiros; return this; }
        public Builder pasesClave(int pasesClave) { this.pasesClave = pasesClave; return this; }
        public Builder regates(int regates) { this.regates = regates; return this; }
        public Builder entradas(int entradas) { this.entradas = entradas; return this; }
        public Builder intercepciones(int intercepciones) { this.intercepciones = intercepciones; return this; }
        public Builder amarillas(int amarillas) { this.amarillas = amarillas; return this; }
        public Builder rojas(int rojas) { this.rojas = rojas; return this; }
        public Builder atajadas(int atajadas) { this.atajadas = atajadas; return this; }
        public Builder golesRecibidos(int golesRecibidos) { this.golesRecibidos = golesRecibidos; return this; }
        public Builder vallaInvicta(int vallaInvicta) { this.vallaInvicta = vallaInvicta; return this; }
        public Builder rating(BigDecimal rating) { this.rating = rating; return this; }
        public Builder fuente(String fuente) { this.fuente = fuente; return this; }

        public MetricaPartido build() {
            return new MetricaPartido(this);
        }
    }

    public Long getId() { return id; }
    public Jugador getJugador() { return jugador; }
    public LocalDate getFechaPartido() { return fechaPartido; }
    public Integer getMinutos() { return minutos; }
    public Boolean getTitular() { return titular; }
    public int getGoles() { return goles; }
    public int getAsistencias() { return asistencias; }
    public int getTiros() { return tiros; }
    public int getPasesClave() { return pasesClave; }
    public int getRegates() { return regates; }
    public int getEntradas() { return entradas; }
    public int getIntercepciones() { return intercepciones; }
    public int getAmarillas() { return amarillas; }
    public int getRojas() { return rojas; }
    public int getAtajadas() { return atajadas; }
    public int getGolesRecibidos() { return golesRecibidos; }
    public int getVallaInvicta() { return vallaInvicta; }
    public BigDecimal getRating() { return rating; }
    public String getFuente() { return fuente; }
    public PartidoExterno getPartidoExterno() { return partidoExterno; }

    public void asociarPartidoExterno(PartidoExterno partidoExterno) {
        this.partidoExterno = partidoExterno;
    }
}
