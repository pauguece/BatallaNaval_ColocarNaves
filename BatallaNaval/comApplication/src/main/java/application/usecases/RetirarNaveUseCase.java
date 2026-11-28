package application.usecases;

import eventbus.IEventPublisher;
import model.aggregate.Partida;

/**
 * Caso de uso para retirar una nave ya colocada, para que el jugador la
 * reubique. Ejecuta la operación en {@link Partida} y publica los eventos que
 * ésta registró.
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class RetirarNaveUseCase {

    private final Partida partida;
    private final IEventPublisher publisher;

    public RetirarNaveUseCase(Partida partida, IEventPublisher publisher) {
        this.partida = partida;
        this.publisher = publisher;
    }

    /**
     * Retira la nave del tablero y publica el resultado ({@code RETIRADA}).
     *
     * @param idJugador id del jugador
     * @param idNave id de la nave
     */
    public void ejecutar(String idJugador, int idNave) {
        // Las solicitudes llegan desde la UI local y desde el hilo del socket: se serializan sobre el agregado.
        synchronized (partida) {
            partida.retirarNave(idJugador, idNave);
            partida.extraerEventos().forEach(publisher::publicar);
        }
    }
}
