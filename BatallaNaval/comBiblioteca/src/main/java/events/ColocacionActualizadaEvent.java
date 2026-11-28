/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package events;

import dtos.NaveDTO;
import enums.ResultadoColocacion;
import java.util.List;

/**
 * Resultado de una operación del CU Colocar Naves (colocar, retirar o
 * confirmar). Lo genera {@code Partida} y lo reciben la pantalla, la red y el
 * control del cliente.
 *
 * @param idJugador id del jugador al que pertenece el resultado
 * @param resultado resultado de la operación
 * @param idNave id de la nave involucrada, o {@code null} si no aplica
 * @param fila fila involucrada, o -1 si no aplica
 * @param columna columna involucrada, o -1 si no aplica
 * @param flota flota actualizada del jugador; vacía cuando se envía al rival
 * @param timestamp momento en que se creó el evento
 * @param esRemoto {@code true} si el evento llegó desde la otra PC
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public record ColocacionActualizadaEvent(
        String idJugador,
        ResultadoColocacion resultado,
        Integer idNave,
        int fila,
        int columna,
        List<NaveDTO> flota,
        long timestamp,
        boolean esRemoto
        ) implements DomainEvent {

    /**
     * Crea un evento local para una operación sobre una nave concreta.
     *
     * @param idJugador id del jugador
     * @param resultado resultado de la operación
     * @param idNave id de la nave
     * @param fila fila involucrada
     * @param columna columna involucrada
     * @param flota flota actualizada del jugador
     */
    public ColocacionActualizadaEvent(String idJugador, ResultadoColocacion resultado, Integer idNave,
            int fila, int columna, List<NaveDTO> flota) {
        this(idJugador, resultado, idNave, fila, columna,
                flota == null ? List.of() : List.copyOf(flota), System.currentTimeMillis(), false);
    }

    /**
     * Crea un evento local sin nave concreta (FLOTA_INCOMPLETA,
     * TABLERO_CONFIRMADO, PARTIDA_INICIADA).
     *
     * @param idJugador id del jugador
     * @param resultado resultado de la operación
     * @param flota flota actualizada del jugador
     */
    public ColocacionActualizadaEvent(String idJugador, ResultadoColocacion resultado, List<NaveDTO> flota) {
        this(idJugador, resultado, null, -1, -1, flota);
    }

    /**
     * Indica si el resultado le interesa a ambos jugadores.
     *
     * @return {@code true} para TABLERO_CONFIRMADO y PARTIDA_INICIADA
     */
    public boolean esPublico() {
        return resultado == ResultadoColocacion.TABLERO_CONFIRMADO
                || resultado == ResultadoColocacion.PARTIDA_INICIADA;
    }

    /**
     * Devuelve una copia sin la flota, para enviarla al rival sin revelar
     * posiciones.
     *
     * @return copia del evento con la flota vacía
     */
    public ColocacionActualizadaEvent sinFlota() {
        return new ColocacionActualizadaEvent(idJugador, resultado, idNave, fila, columna, List.of(), timestamp, esRemoto);
    }

    /**
     * Devuelve una copia marcada como remota, para publicarla al recibirla por
     * red.
     *
     * @return copia del evento con {@code esRemoto = true}
     */
    @Override
    public DomainEvent comoRemoto() {
        return new ColocacionActualizadaEvent(idJugador, resultado, idNave, fila, columna, flota, timestamp, true);
    }
}
