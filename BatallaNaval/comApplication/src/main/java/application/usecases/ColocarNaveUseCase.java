package application.usecases;

import enums.Orientacion;
import eventbus.IEventPublisher;
import model.aggregate.Partida;

/**
 * Caso de uso para colocar una nave en el tablero de un jugador. Ejecuta la
 * operación en {@link Partida} y publica los eventos que ésta registró.
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class ColocarNaveUseCase {

    private final Partida partida;
    private final IEventPublisher publisher;

    public ColocarNaveUseCase(Partida partida, IEventPublisher publisher) {
        this.partida = partida;
        this.publisher = publisher;
    }

    /**
     * Intenta colocar la nave y publica el resultado ({@code COLOCADA} o
     * {@code POSICION_INVALIDA}).
     *
     * @param idJugador id del jugador
     * @param idNave id de la nave
     * @param fila fila de inicio
     * @param col columna de inicio
     * @param orientacion orientación de la nave
     */
    public void ejecutar(String idJugador, int idNave, int fila, int col, Orientacion orientacion) {
        // Las solicitudes llegan desde la UI local y desde el hilo del socket: se serializan sobre el agregado.
        synchronized (partida) {
            partida.colocarNave(idJugador, idNave, fila, col, orientacion);
            partida.extraerEventos().forEach(publisher::publicar);
        }
    }
}
