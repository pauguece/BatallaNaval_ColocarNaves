package red;

import eventbus.IEventPublisher;
import eventbus.IEventSubscriber;
import events.ColocacionActualizadaEvent;
import events.DisparoProcesadoEvent;
import events.DomainEvent;
import events.PartidaFinalizadaEvent;
import events.PartidaSincronizadaEvent;
import events.SolicitudAbandonarEvent;
import events.SolicitudColocarNaveEvent;
import events.SolicitudConfirmarTableroEvent;
import events.SolicitudDisparoEvent;
import events.SolicitudRetirarNaveEvent;
import events.TiempoTickEvent;
import events.TurnoCambiadoEvent;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Comunicación por socket TCP entre las dos PCs. Envía al otro jugador los
 * eventos locales que le interesan y publica en el bus local los eventos que
 * llegan de él, marcados como remotos.
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class GestorRedSocket implements ISocket {

    /**
     * Bus donde se publican los eventos recibidos por red.
     */
    private final IEventPublisher publisher;
    /**
     * Socket servidor; solo se usa en el PC Jugador 1.
     */
    private ServerSocket serverSocket;
    /**
     * Conexión activa con la otra PC.
     */
    private Socket socket;
    /**
     * Flujo para enviar eventos.
     */
    private ObjectOutputStream out;
    /**
     * Flujo para recibir eventos.
     */
    private ObjectInputStream in;
    /**
     * Indica si la conexión está abierta.
     */
    private volatile boolean activo = false;
    /**
     * Id del jugador de esta PC; sirve para no enviar su información privada.
     */
    private volatile String idJugadorLocal;

    /**
     * Crea el gestor y lo suscribe a los eventos que deben enviarse por red.
     *
     * @param publisher bus donde se publican los eventos recibidos
     * @param subscriber bus del que se escuchan los eventos a enviar
     */
    public GestorRedSocket(IEventPublisher publisher, IEventSubscriber subscriber) {
        this.publisher = publisher;
        suscribirEventosLocales(subscriber);
    }

    /**
     * Registra los eventos que se reenvían a la otra PC.
     *
     * @param subscriber bus local
     */
    private void suscribirEventosLocales(IEventSubscriber subscriber) {
        // Eventos generados por el Cliente hacia el Servidor
        subscriber.suscribir(PartidaSincronizadaEvent.class, this::reenviarSiEsLocal);
        subscriber.suscribir(SolicitudDisparoEvent.class, this::reenviarSiEsLocal);
        subscriber.suscribir(SolicitudAbandonarEvent.class, this::reenviarSiEsLocal);
        subscriber.suscribir(SolicitudColocarNaveEvent.class, this::reenviarSiEsLocal);
        subscriber.suscribir(SolicitudRetirarNaveEvent.class, this::reenviarSiEsLocal);
        subscriber.suscribir(SolicitudConfirmarTableroEvent.class, this::reenviarSiEsLocal);

        // Eventos autoritativos generados por el Servidor hacia el Cliente
        subscriber.suscribir(DisparoProcesadoEvent.class, this::reenviarSiEsLocal);
        subscriber.suscribir(TurnoCambiadoEvent.class, this::reenviarSiEsLocal);
        subscriber.suscribir(TiempoTickEvent.class, this::reenviarSiEsLocal);
        subscriber.suscribir(PartidaFinalizadaEvent.class, this::reenviarSiEsLocal);
        subscriber.suscribir(ColocacionActualizadaEvent.class, this::reenviarColocacion);
    }

    /**
     * Envía un evento de colocación sin revelar la flota del jugador local. Los
     * públicos (TABLERO_CONFIRMADO, PARTIDA_INICIADA) se envían sin flota; los
     * privados solo se envían si pertenecen al otro jugador.
     *
     * @param evento evento de colocación publicado localmente
     */
    private void reenviarColocacion(ColocacionActualizadaEvent evento) {
        if (evento.esRemoto()) {
            return;
        }
        boolean esDelJugadorLocal = idJugadorLocal != null && idJugadorLocal.equals(evento.idJugador());
        if (evento.esPublico()) {
            enviarEvento(evento.sinFlota());
        } else if (!esDelJugadorLocal) {
            enviarEvento(evento);
        }
    }

    @Override
    public void setIdJugadorLocal(String idJugadorLocal) {
        this.idJugadorLocal = idJugadorLocal;
    }

    private void reenviarSiEsLocal(DomainEvent evento) {
        if (!evento.esRemoto()) {
            enviarEvento(evento);
        }
    }

    /**
     * Abre el puerto y espera la conexión del Jugador 2. Bloquea hasta que se
     * conecta.
     *
     * @param puerto puerto TCP
     * @throws IOException si no se puede abrir el puerto o falla la conexión
     */
    @Override
    public void iniciarServidor(int puerto) throws IOException {
        serverSocket = new ServerSocket(puerto);
        System.out.println("[RED - SERVIDOR] Esperando conexión en puerto " + puerto + "...");
        socket = serverSocket.accept();
        System.out.println("[RED - SERVIDOR] Jugador 2 conectado desde: " + socket.getInetAddress());
        inicializarFlujos();
    }

    @Override
    public void conectarCliente(String host, int puerto) throws IOException {
        System.out.println("[RED - CLIENTE] Conectando a " + host + ":" + puerto + "...");
        socket = new Socket(host, puerto);
        System.out.println("[RED - CLIENTE] Conectado al servidor.");
        inicializarFlujos();
    }

    private void inicializarFlujos() throws IOException {
        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();
        in = new ObjectInputStream(socket.getInputStream());
        activo = true;

        Thread hiloEscucha = new Thread(this::escucharMensajes, "Hilo-Escucha-Socket");
        hiloEscucha.setDaemon(true);
        hiloEscucha.start();
    }

    /**
     * Lee los eventos que llegan de la otra PC y los publica en el bus local
     * como remotos. Corre en su propio hilo mientras la conexión esté activa.
     */
    private void escucharMensajes() {
        try {
            while (activo && socket != null && !socket.isClosed()) {
                Object recibido = in.readObject();
                if (recibido instanceof DomainEvent evento) {
                    publisher.publicar(evento.comoRemoto());
                }
            }
        } catch (IOException | ClassNotFoundException e) {
            if (activo) {
                System.err.println("[RED] Conexión perdida con el oponente: " + e.getMessage());
            }
        }
    }

    @Override
    public synchronized void enviarEvento(DomainEvent evento) {
        if (out == null || !activo) {
            return;
        }
        try {
            out.writeObject(evento);
            out.flush();
            out.reset();
        } catch (IOException e) {
            System.err.println("[RED] Error enviando evento: " + e.getMessage());
        }
    }

    @Override
    public void cerrar() {
        activo = false;
        try {
            if (socket != null) {
                socket.close();
            }
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
        }
    }
}
