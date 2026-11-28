package application;

import dtos.CoordenadaDTO;
import dtos.JugadorDTO;
import dtos.NaveDTO;
import dtos.ResumenFlotaDTO;
import dtos.TableroDTO;
import enums.EstadoCasilla;
import enums.Orientacion;
import enums.ResultadoDisparo;
import enums.TipoNave;
import eventbus.IEventPublisher;
import eventbus.IEventSubscriber;
import events.ColocacionActualizadaEvent;
import events.DisparoProcesadoEvent;
import events.PartidaSincronizadaEvent;
import events.SolicitudAbandonarEvent;
import events.SolicitudColocarNaveEvent;
import events.SolicitudConfirmarTableroEvent;
import events.SolicitudDisparoEvent;
import events.SolicitudRetirarNaveEvent;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class ControlJuegoCliente implements IControlJuego {

    private JugadorDTO jugadorLocal;
    private JugadorDTO jugadorRival;
    private volatile List<NaveDTO> flotaLocal;
    private volatile TableroDTO tableroPropio;
    private ResumenFlotaDTO resumenFlotaRival;
    private final IEventPublisher publisher;

    /**
     * El PC del Jugador 2 no tiene dominio: la flota empieza sin colocar y cada
     * cambio lo valida el Servidor, que responde con
     * ColocacionActualizadaEvent.
     */
    public ControlJuegoCliente(JugadorDTO jugadorLocal, IEventPublisher publisher, IEventSubscriber subscriber) {
        this.jugadorLocal = jugadorLocal;
        this.flotaLocal = crearFlotaSinColocar();
        this.tableroPropio = construirTableroInicial(flotaLocal);
        this.resumenFlotaRival = ResumenFlotaDTO.vacio();
        this.publisher = publisher;

        registrarSuscriptoresServidor(subscriber);
    }

    /**
     * Mismos ids que crea Jugador en el Servidor (posición en
     * TipoNave.flotaReglamentaria()).
     */
    private static List<NaveDTO> crearFlotaSinColocar() {
        List<NaveDTO> flota = new ArrayList<>();
        List<TipoNave> tipos = TipoNave.flotaReglamentaria();
        for (int i = 0; i < tipos.size(); i++) {
            flota.add(new NaveDTO(i, tipos.get(i), Orientacion.VERTICAL, -1, -1, false));
        }
        return List.copyOf(flota);
    }

    /**
     * Se une a la partida del Servidor. La flota se coloca después, nave por
     * nave.
     */
    public void unirseAPartida() {
        publisher.publicar(new PartidaSincronizadaEvent(
                jugadorLocal,
                List.of(),
                ResumenFlotaDTO.vacio(),
                false
        ));
    }

    private void registrarSuscriptoresServidor(IEventSubscriber subscriber) {
        // Respuesta del Servidor a nuestras solicitudes de colocación: actualizar la flota local
        subscriber.suscribir(ColocacionActualizadaEvent.class, event -> {
            if (!event.esRemoto() || !jugadorLocal.id().equals(event.idJugador())) {
                return;
            }
            if (event.flota() != null && !event.flota().isEmpty()) {
                this.flotaLocal = List.copyOf(event.flota());
                this.tableroPropio = construirTableroInicial(this.flotaLocal);
            }
        });

        // Respuesta inicial del Servidor con datos del Jugador 1
        subscriber.suscribir(PartidaSincronizadaEvent.class, event -> {
            if (!event.esRemoto() || !event.esRespuestaServidor()) {
                return;
            }
            this.jugadorRival = event.jugadorEmisor();
            if (event.resumenFlotaEmisor() != null) {
                this.resumenFlotaRival = event.resumenFlotaEmisor();
            }
        });

        // Resultado de cualquier disparo resuelto por el Servidor
        subscriber.suscribir(DisparoProcesadoEvent.class, event -> {
            if (!event.esRemoto()) {
                return;
            }

            if (event.idJugadorDisparador().equals(jugadorLocal.id())) {
                this.jugadorLocal = new JugadorDTO(
                        jugadorLocal.id(), jugadorLocal.nombre(), jugadorLocal.color(), event.puntajeDisparador()
                );
                this.resumenFlotaRival = event.resumenFlotaRival();
            } else {
                // El Servidor disparó sobre nuestro tablero: actualizar estado visual del minimapa
                EstadoCasilla[][] estados = tableroPropio.estados();
                if (event.resultado() == ResultadoDisparo.AGUA) {
                    estados[event.fila()][event.columna()] = EstadoCasilla.AGUA;
                } else if (event.resultado() == ResultadoDisparo.HUNDIDA && event.casillasHundidas() != null) {
                    for (CoordenadaDTO c : event.casillasHundidas()) {
                        estados[c.fila()][c.columna()] = EstadoCasilla.HUNDIDA;
                    }
                } else {
                    estados[event.fila()][event.columna()] = EstadoCasilla.IMPACTADA;
                }
            }
        });
    }

    private TableroDTO construirTableroInicial(List<NaveDTO> flota) {
        EstadoCasilla[][] estados = new EstadoCasilla[10][10];
        for (int f = 0; f < 10; f++) {
            for (int c = 0; c < 10; c++) {
                estados[f][c] = EstadoCasilla.SIN_DISPARAR;
            }
        }
        List<CoordenadaDTO> casillasConNave = new ArrayList<>();
        for (NaveDTO n : flota) {
            if (!n.colocada()) {
                continue;
            }
            int tamano = n.tipo().getTamano();
            for (int i = 0; i < tamano; i++) {
                int f = (n.orientacion() == Orientacion.VERTICAL) ? n.filaInicio() + i : n.filaInicio();
                int c = (n.orientacion() == Orientacion.HORIZONTAL) ? n.colInicio() + i : n.colInicio();
                casillasConNave.add(new CoordenadaDTO(f, c));
            }
        }
        return new TableroDTO(estados, casillasConNave);
    }

    // CU Colocar Naves
    @Override
    public void colocarNave(int idNave, int fila, int col, Orientacion orientacion) {
        publisher.publicar(new SolicitudColocarNaveEvent(jugadorLocal.id(), idNave, fila, col, orientacion));
    }

    @Override
    public void retirarNave(int idNave) {
        publisher.publicar(new SolicitudRetirarNaveEvent(jugadorLocal.id(), idNave));
    }

    @Override
    public void confirmarTablero() {
        publisher.publicar(new SolicitudConfirmarTableroEvent(jugadorLocal.id()));
    }

    @Override
    public List<NaveDTO> getFlotaLocalDTO() {
        return flotaLocal;
    }

    @Override
    public void iniciarPartida() {
        // El Servidor controla el inicio y el reloj autoritativo
    }

    @Override
    public void disparar(int fila, int col) {
        publisher.publicar(new SolicitudDisparoEvent(jugadorLocal.id(), fila, col));
    }

    @Override
    public void abandonarPartida() {
        publisher.publicar(new SolicitudAbandonarEvent(jugadorLocal.id()));
    }

    @Override
    public JugadorDTO getJugadorLocalDTO() {
        return jugadorLocal;
    }

    @Override
    public JugadorDTO getJugadorRivalDTO() {
        return jugadorRival;
    }

    @Override
    public TableroDTO getTableroPropioDTO() {
        return tableroPropio;
    }

    @Override
    public ResumenFlotaDTO getResumenFlotaRivalDTO() {
        return resumenFlotaRival;
    }
}
