package model.aggregate;

import dtos.ConteoNavesDTO;
import dtos.CoordenadaDTO;
import dtos.NaveDTO;
import dtos.ResumenFlotaDTO;
import enums.EstadoPartida;
import enums.MotivoFin;
import enums.Orientacion;
import enums.ResultadoColocacion;
import enums.ResultadoDisparo;
import enums.TipoNave;
import events.ColocacionActualizadaEvent;
import events.DisparoProcesadoEvent;
import events.DomainEvent;
import events.PartidaFinalizadaEvent;
import events.TiempoTickEvent;
import events.TurnoCambiadoEvent;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;
import java.util.function.Consumer;
import model.entity.Jugador;
import model.entity.Nave;
import model.entity.Tablero;
import model.valueObject.Casilla;
import model.valueObject.ConteoNaves;
import model.valueObject.Disparo;
import model.valueObject.ResumenFlota;

/**
 * Raíz del agregado del juego. Toda modificación a jugadores, tableros y naves
 * pasa por esta clase, que aplica las reglas y registra los eventos de dominio
 * resultantes para que la capa de aplicación los publique.
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class Partida {

    private EstadoPartida estado;
    private Jugador jugadorTurno;
    private Jugador ganador;
    private MotivoFin motivoFin;
    private int tiempoRestante;
    private LocalDateTime inicioTurno;
    private ResultadoColocacion resultadoColocacion;

    private final List<Jugador> jugadores;
    private final List<DomainEvent> eventosPendientes;
    private Timer timer;
    private Consumer<DomainEvent> publicadorAsincrono;

    public Partida() {
        this.estado = EstadoPartida.ESPERANDO_JUGADOR;
        this.jugadores = new ArrayList<>();
        this.eventosPendientes = new ArrayList<>();
        this.tiempoRestante = 30;
    }

    public void setPublicadorAsincrono(Consumer<DomainEvent> publicadorAsincrono) {
        this.publicadorAsincrono = publicadorAsincrono;
    }

    public void iniciarPartida(boolean esServidorAutoritativo) {
        if (jugadores.size() == 2) {
            this.estado = EstadoPartida.EN_CURSO;
            this.jugadorTurno = jugadores.get(0);
            reiniciarTiempo();
            if (esServidorAutoritativo) {
                iniciarTemporizador();
            }
        }
    }

    public void iniciarTemporizador() {
        if (timer != null) {
            timer.cancel();
        }
        reiniciarTiempo();
        timer = new Timer(true);
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                if (estado != EstadoPartida.EN_CURSO) {
                    cancel();
                    return;
                }
                tiempoRestante--;
                if (tiempoRestante <= 0) {
                    actualizarTurno("¡Tiempo agotado! Se pierde el turno.");
                    if (publicadorAsincrono != null) {
                        extraerEventos().forEach(publicadorAsincrono);
                    }
                } else if (publicadorAsincrono != null) {
                    publicadorAsincrono.accept(new TiempoTickEvent(tiempoRestante));
                }
            }
        }, 1000, 1000);
    }

    //  CU Colocar Naves
    /**
     * Intenta colocar una nave en el tablero del jugador. El resultado puede
     * ser COLOCADA o POSICION_INVALIDA, y se registra en un
     * {@link ColocacionActualizadaEvent}.
     *
     * @param idJugador id del jugador
     * @param idNave id de la nave (0 a 10)
     * @param fila fila de inicio
     * @param col columna de inicio
     * @param orientacion orientación de la nave
     */
    public void colocarNave(String idJugador, int idNave, int fila, int col, Orientacion orientacion) {
        Jugador jugador = buscarJugadorPorId(idJugador);
        if (jugador == null || !puedeEditarTablero(jugador)) {
            return;
        }

        Nave nave = jugador.obtenerNave(idNave);
        boolean colocada = false;
        if (nave != null && !nave.isColocada()) {
            nave.setOrientacion(orientacion);
            Tablero tablero = jugador.getTableroPropio();
            colocada = tablero.colocarNave(nave, fila, col);
        }
        setResultado(colocada ? ResultadoColocacion.COLOCADA : ResultadoColocacion.POSICION_INVALIDA);
        registrarEvento(new ColocacionActualizadaEvent(
                idJugador, resultadoColocacion, idNave, fila, col, getFlota(idJugador)));
    }

    /**
     * Quita una nave colocada del tablero del jugador para que pueda
     * reubicarla. Si lo logra, registra un evento con resultado RETIRADA.
     *
     * @param idJugador id del jugador
     * @param idNave id de la nave
     */
    public void retirarNave(String idJugador, int idNave) {
        Jugador jugador = buscarJugadorPorId(idJugador);
        if (jugador == null || !puedeEditarTablero(jugador)) {
            return;
        }

        Nave nave = jugador.obtenerNave(idNave);
        if (nave == null || !nave.isColocada()) {
            return;
        }

        Tablero tablero = jugador.getTableroPropio();
        if (tablero.retirarNave(nave)) {
            setResultado(ResultadoColocacion.RETIRADA);
            registrarEvento(new ColocacionActualizadaEvent(
                    idJugador, resultadoColocacion, idNave, -1, -1, getFlota(idJugador)));
        }
    }

    /**
     * Confirma el tablero del jugador si tiene todas sus naves colocadas; si
     * no, registra FLOTA_INCOMPLETA. Cuando ambos jugadores confirman, inicia
     * la partida y registra PARTIDA_INICIADA.
     *
     * @param idJugador id del jugador
     */
    public void confirmarTablero(String idJugador) {
        Jugador jugador = buscarJugadorPorId(idJugador);
        if (jugador == null || !puedeEditarTablero(jugador)) {
            return;
        }

        Tablero tablero = jugador.getTableroPropio();
        if (!tablero.todasNavesColocadas()) {
            setResultado(ResultadoColocacion.FLOTA_INCOMPLETA);
            registrarEvento(new ColocacionActualizadaEvent(idJugador, resultadoColocacion, getFlota(idJugador)));
            return;
        }

        tablero.setConfirmado(true);
        setResultado(ResultadoColocacion.TABLERO_CONFIRMADO);
        registrarEvento(new ColocacionActualizadaEvent(idJugador, resultadoColocacion, getFlota(idJugador)));

        if (ambosTablerosConfirmados()) {
            iniciarPartida(true);
            setResultado(ResultadoColocacion.PARTIDA_INICIADA);
            registrarEvento(new ColocacionActualizadaEvent(
                    jugadorTurno.getId(), resultadoColocacion, Collections.emptyList()));
        }
    }

    /**
     * Indica si los dos jugadores ya confirmaron su tablero.
     *
     * @return {@code true} si hay dos jugadores y ambos confirmaron
     */
    public boolean ambosTablerosConfirmados() {
        return jugadores.size() == 2
                && jugadores.stream().allMatch(j -> j.getTableroPropio().isConfirmado());
    }

    /**
     * Indica si un jugador ya confirmó su tablero.
     *
     * @param idJugador id del jugador
     * @return {@code true} si el jugador existe y confirmó
     */
    public boolean tableroConfirmado(String idJugador) {
        Jugador j = buscarJugadorPorId(idJugador);
        return j != null && j.getTableroPropio().isConfirmado();
    }

    /**
     * Indica si el jugador todavía puede modificar su tablero: la partida está
     * en fase de colocación y él no ha confirmado.
     *
     * @param jugador jugador a revisar
     * @return {@code true} si puede colocar, retirar o confirmar
     */
    private boolean puedeEditarTablero(Jugador jugador) {
        boolean faseColocacion = estado == EstadoPartida.ESPERANDO_JUGADOR
                || estado == EstadoPartida.COLOCANDO_NAVES;
        return faseColocacion && !jugador.getTableroPropio().isConfirmado();
    }

    /**
     * Guarda el resultado de la última operación de colocación.
     *
     * @param resultado resultado obtenido
     */
    private void setResultado(ResultadoColocacion resultado) {
        this.resultadoColocacion = resultado;
    }

    /**
     * Devuelve el resultado de la última operación de colocación.
     *
     * @return último resultado de colocación
     */
    public ResultadoColocacion getResultadoColocacion() {
        return resultadoColocacion;
    }

    /**
     * Devuelve las 11 naves del jugador, colocadas o no, como DTOs. Las naves
     * sin colocar tienen fila y columna en -1.
     *
     * @param idJugador id del jugador
     * @return flota del jugador, o lista vacía si no existe
     */
    public List<NaveDTO> getFlota(String idJugador) {
        Jugador jugador = buscarJugadorPorId(idJugador);
        if (jugador == null) {
            return Collections.emptyList();
        }
        List<NaveDTO> flota = new ArrayList<>();
        for (Nave n : jugador.getNaves()) {
            if (n.isColocada() && !n.getCasillasOcupadas().isEmpty()) {
                Casilla inicio = n.getCasillasOcupadas().get(0);
                flota.add(new NaveDTO(n.getId(), n.getTipo(), n.getOrientacion(),
                        inicio.getFila(), inicio.getColumna(), true));
            } else {
                flota.add(new NaveDTO(n.getId(), n.getTipo(), n.getOrientacion(), -1, -1, false));
            }
        }
        return flota;
    }

    // =====================================================================
    //  CU Disparar
    // =====================================================================
    public void procesarDisparo(String idJugadorDisparador, int fila, int col) {
        Jugador disparador = buscarJugadorPorId(idJugadorDisparador);
        if (disparador == null || estado != EstadoPartida.EN_CURSO || !validarTurno(disparador) || !validarTiempo()) {
            return;
        }

        Jugador rival = obtenerRival(disparador);
        Tablero tableroRival = rival.getTableroPropio();

        if (!tableroRival.validarDisparo(fila, col)) {
            return;
        }

        ResultadoDisparo resultado = tableroRival.verificarImpacto(fila, col);
        disparador.realizarDisparo(new Disparo(disparador, fila, col, resultado));
        calcularPuntaje(disparador, resultado);

        List<CoordenadaDTO> casillasHundidas = (resultado == ResultadoDisparo.HUNDIDA)
                ? tableroRival.obtenerCasillasNaveEn(fila, col).stream()
                        .map(c -> new CoordenadaDTO(c.getFila(), c.getColumna()))
                        .toList()
                : Collections.emptyList();

        ResumenFlotaDTO resumenDTO = mapearResumen(tableroRival.resumirFlota());
        String aviso = (resultado == ResultadoDisparo.AGUA) ? "¡Agua! Se pierde el turno." : null;

        registrarEvento(new DisparoProcesadoEvent(
                disparador.getId(), fila, col, resultado, casillasHundidas, resumenDTO, disparador.getPuntajePartida(), aviso
        ));

        if (resultado == ResultadoDisparo.AGUA) {
            actualizarTurno(null);
        } else if (timer != null) {
            iniciarTemporizador();
        } else {
            reiniciarTiempo();
        }

        verificarFinPartida();
    }

    public void actualizarTurno(String mensajeAviso) {
        if (jugadores.size() == 2) {
            this.jugadorTurno = (this.jugadorTurno.equals(jugadores.get(0)))
                    ? jugadores.get(1)
                    : jugadores.get(0);

            if (timer != null) {
                iniciarTemporizador();
            } else {
                reiniciarTiempo();
            }
            registrarEvento(new TurnoCambiadoEvent(this.jugadorTurno.getId(), mensajeAviso));
        }
    }

    public void aplicarCambioTurnoRemoto(String idNuevoTurno) {
        Jugador nuevo = buscarJugadorPorId(idNuevoTurno);
        if (nuevo != null) {
            this.jugadorTurno = nuevo;
            reiniciarTiempo();
        }
    }

    public void procesarRendicion(String idJugadorQueSeRinde) {
        if (this.estado == EstadoPartida.FINALIZADA) {
            return;
        }
        detenerTemporizador();

        Jugador perdedor = buscarJugadorPorId(idJugadorQueSeRinde);
        Jugador rival = obtenerRival(perdedor);
        if (rival != null) {
            this.ganador = rival;
        }
        this.estado = EstadoPartida.FINALIZADA;
        this.motivoFin = MotivoFin.ABANDONO;
        registrarEvento(new PartidaFinalizadaEvent(ganador != null ? ganador.getId() : null, motivoFin));
    }

    public void aplicarFinRemoto(String idGanador, MotivoFin motivo) {
        detenerTemporizador();
        this.ganador = buscarJugadorPorId(idGanador);
        this.motivoFin = motivo;
        this.estado = EstadoPartida.FINALIZADA;
    }

    public void verificarFinPartida() {
        for (Jugador j : jugadores) {
            Jugador rival = obtenerRival(j);
            if (rival != null && rival.getTableroPropio().todasNavesHundidas()) {
                detenerTemporizador();
                this.ganador = j;
                this.estado = EstadoPartida.FINALIZADA;
                this.motivoFin = MotivoFin.FLOTA_HUNDIDA;
                registrarEvento(new PartidaFinalizadaEvent(ganador.getId(), motivoFin));
                break;
            }
        }
    }

    public void calcularPuntaje(Jugador jugador, ResultadoDisparo resultado) {
        if (resultado == ResultadoDisparo.HUNDIDA) {
            jugador.setPuntajePartida(jugador.getPuntajePartida() + 1);
        }
    }

    public boolean validarTurno(Jugador j) {
        return this.jugadorTurno != null && this.jugadorTurno.equals(j);
    }

    public boolean validarTiempo() {
        return this.tiempoRestante > 0;
    }

    public void reiniciarTiempo() {
        this.tiempoRestante = 30;
        this.inicioTurno = LocalDateTime.now();
    }

    public void detenerTemporizador() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    public void agregarJugador(Jugador j) {
        if (jugadores.size() < 2 && buscarJugadorPorId(j.getId()) == null) {
            jugadores.add(j);
            if (jugadorTurno == null) {
                jugadorTurno = j;
            }
            if (jugadores.size() == 2 && estado == EstadoPartida.ESPERANDO_JUGADOR) {
                estado = EstadoPartida.COLOCANDO_NAVES;
            }
        }
    }

    public void registrarJugadorComoPrimero(Jugador j1) {
        jugadores.remove(j1);
        jugadores.add(0, j1);
        this.jugadorTurno = j1;
    }

    public Jugador buscarJugadorPorId(String id) {
        return jugadores.stream().filter(j -> j.getId().equals(id)).findFirst().orElse(null);
    }

    public Jugador obtenerRival(Jugador jugador) {
        return jugadores.stream().filter(j -> !j.equals(jugador)).findFirst().orElse(null);
    }

    private void registrarEvento(DomainEvent event) {
        eventosPendientes.add(event);
    }

    /**
     * Devuelve los eventos pendientes y vacía la lista, para que cada evento se
     * publique una sola vez.
     *
     * @return eventos registrados desde la última extracción
     */
    public synchronized List<DomainEvent> extraerEventos() {
        List<DomainEvent> copia = new ArrayList<>(eventosPendientes);
        eventosPendientes.clear();
        return copia;
    }

    private ResumenFlotaDTO mapearResumen(ResumenFlota resumen) {
        Map<TipoNave, ConteoNavesDTO> map = new EnumMap<>(TipoNave.class);
        for (TipoNave t : TipoNave.values()) {
            ConteoNaves c = resumen.get(t);
            map.put(t, new ConteoNavesDTO(c.getSinDanos(), c.getDanadas(), c.getHundidas()));
        }
        return new ResumenFlotaDTO(map);
    }

    public EstadoPartida getEstado() {
        return estado;
    }

    public Jugador getJugadorTurno() {
        return jugadorTurno;
    }

    public Jugador getGanador() {
        return ganador;
    }

    public int getTiempoRestante() {
        return tiempoRestante;
    }

    public List<Jugador> getJugadores() {
        return jugadores;
    }
}
