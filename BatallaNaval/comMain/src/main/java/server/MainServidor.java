package server;

import application.ControlJuegoServidor;
import application.IControlJuego;
import eventbus.EventBus;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import model.aggregate.Partida;
import model.entity.Jugador;
import red.GestorRedSocket;
import red.ISocket;
import ui.PantallaColocarNaves;

/**
 * Punto de entrada del PC Jugador 1 (servidor de socket). Contiene el dominio,
 * así que valida tanto sus propias acciones como las del Jugador 2, que llegan
 * por red como eventos de solicitud.
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class MainServidor {

    /**
     * Puerto TCP en el que el servidor espera la conexión del Jugador 2.
     */
    private static final int PUERTO_TCP = 5000;

    /**
     * Crea el bus de eventos, la red, la partida con el Jugador 1 y su control;
     * abre la pantalla de colocar naves y espera la conexión del Jugador 2 en
     * un hilo aparte.
     *
     * @param args argumentos de línea de comandos (no se usan)
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            EventBus eventBus = new EventBus();
            ISocket gestorRed = new GestorRedSocket(eventBus, eventBus);

            Partida partida = new Partida();
            Jugador j1 = new Jugador("J1", "Jugador 1", "#1E5AC8");   // crea sus 11 naves sin colocar
            partida.agregarJugador(j1);
            gestorRed.setIdJugadorLocal(j1.getId());

            IControlJuego controlJuego = new ControlJuegoServidor(partida, j1.getId(), eventBus, eventBus);

            // Al iniciar la partida esta pantalla abre PantallaDisparar
            PantallaColocarNaves pantalla = new PantallaColocarNaves(controlJuego, eventBus, true);
            pantalla.setVisible(true);

            new Thread(() -> {
                try {
                    gestorRed.iniciarServidor(PUERTO_TCP);
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                            pantalla, "Error al iniciar servidor: " + ex.getMessage(), "Error Red", JOptionPane.ERROR_MESSAGE
                    ));
                }
            }, "Hilo-Servidor-TCP").start();
        });
    }
}
