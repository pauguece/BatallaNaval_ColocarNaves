package application;

import application.mapper.DomainMapper;
import application.usecases.ColocarNaveUseCase;
import application.usecases.ConfirmarTableroUseCase;
import application.usecases.IniciarPartidaUseCase;
import application.usecases.RealizarDisparoUseCase;
import application.usecases.RendirseUseCase;
import application.usecases.RetirarNaveUseCase;
import dtos.JugadorDTO;
import dtos.NaveDTO;
import dtos.ResumenFlotaDTO;
import dtos.TableroDTO;
import enums.EstadoPartida;
import enums.Orientacion;
import enums.ResultadoColocacion;
import eventbus.IEventPublisher;
import eventbus.IEventSubscriber;
import events.ColocacionActualizadaEvent;
import events.PartidaSincronizadaEvent;
import events.SolicitudAbandonarEvent;
import events.SolicitudColocarNaveEvent;
import events.SolicitudConfirmarTableroEvent;
import events.SolicitudDisparoEvent;
import events.SolicitudRetirarNaveEvent;
import java.util.Collections;
import java.util.List;
import model.aggregate.Partida;
import model.entity.Jugador;

/**
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class ControlJuegoServidor implements IControlJuego {

    private final Partida partida;
    private final String idJugadorLocal;
    private final IEventPublisher publisher;
    private final IniciarPartidaUseCase iniciarUC;
    private final RealizarDisparoUseCase dispararUC;
    private final RendirseUseCase rendirseUC;
    private final ColocarNaveUseCase colocarNaveUC;
    private final RetirarNaveUseCase retirarNaveUC;
    private final ConfirmarTableroUseCase confirmarTableroUC;

    public ControlJuegoServidor(Partida partida, String idJugadorLocal,
            IEventPublisher publisher, IEventSubscriber subscriber) {
        this.partida = partida;
        this.idJugadorLocal = idJugadorLocal;
        this.publisher = publisher;
        this.iniciarUC = new IniciarPartidaUseCase(partida, publisher);
        this.dispararUC = new RealizarDisparoUseCase(partida, publisher);
        this.rendirseUC = new RendirseUseCase(partida, publisher);
        this.colocarNaveUC = new ColocarNaveUseCase(partida, publisher);
        this.retirarNaveUC = new RetirarNaveUseCase(partida, publisher);
        this.confirmarTableroUC = new ConfirmarTableroUseCase(partida, publisher);

        registrarSuscriptoresCliente(subscriber);
    }

    private void registrarSuscriptoresCliente(IEventSubscriber subscriber) {
        // El Cliente (PC 2) se conecta: se agrega como rival y empieza la fase de colocación
        subscriber.suscribir(PartidaSincronizadaEvent.class, event -> {
            if (!event.esRemoto() || event.esRespuestaServidor()) {
                return;
            }

            JugadorDTO dtoRival = event.jugadorEmisor();
            synchronized (partida) {
                if (partida.buscarJugadorPorId(dtoRival.id()) == null) {
                    // El Jugador crea sus 11 naves sin colocar; las coloca después con SolicitudColocarNaveEvent
                    partida.agregarJugador(new Jugador(dtoRival.id(), dtoRival.nombre(), dtoRival.color()));
                }
            }
            responderSincronizacion();

            // Si el Jugador 1 ya había confirmado antes de que llegara el Jugador 2, se le avisa
            if (partida.tableroConfirmado(idJugadorLocal)) {
                publisher.publicar(new ColocacionActualizadaEvent(
                        idJugadorLocal, ResultadoColocacion.TABLERO_CONFIRMADO, Collections.emptyList()));
            }
        });

        // CU Colocar Naves - solicitudes del Cliente 
        subscriber.suscribir(SolicitudColocarNaveEvent.class, event -> {
            if (!event.esRemoto()) {
                return;
            }
            colocarNaveUC.ejecutar(event.idJugador(), event.idNave(), event.fila(), event.columna(), event.orientacion());
        });

        subscriber.suscribir(SolicitudRetirarNaveEvent.class, event -> {
            if (!event.esRemoto()) {
                return;
            }
            retirarNaveUC.ejecutar(event.idJugador(), event.idNave());
        });

        subscriber.suscribir(SolicitudConfirmarTableroEvent.class, event -> {
            if (!event.esRemoto()) {
                return;
            }
            confirmarTableroUC.ejecutar(event.idJugador());
            sincronizarSiInicioLaPartida();
        });

        // El Cliente solicita disparar a una casilla
        subscriber.suscribir(SolicitudDisparoEvent.class, event -> {
            if (!event.esRemoto()) {
                return;
            }
            dispararUC.ejecutar(event.idJugador(), event.fila(), event.columna());
        });

        // El Cliente solicita abandonar la partida
        subscriber.suscribir(SolicitudAbandonarEvent.class, event -> {
            if (!event.esRemoto()) {
                return;
            }
            rendirseUC.ejecutar(event.idJugador());
        });
    }

    /**
     * Envía al Cliente los datos del Jugador 1 (sin coordenadas de sus naves,
     * solo el resumen).
     */
    private void responderSincronizacion() {
        Jugador local = partida.buscarJugadorPorId(idJugadorLocal);
        ResumenFlotaDTO resumenServidor = DomainMapper.toResumenFlotaDTO(local.getTableroPropio().resumirFlota());
        publisher.publicar(new PartidaSincronizadaEvent(
                DomainMapper.toJugadorDTO(local),
                Collections.emptyList(),
                resumenServidor,
                true
        ));
    }

    /**
     * Al iniciar la partida el Cliente necesita el resumen de la flota ya
     * colocada del Jugador 1.
     */
    private void sincronizarSiInicioLaPartida() {
        if (partida.getEstado() == EstadoPartida.EN_CURSO) {
            responderSincronizacion();
        }
    }

    // CU Colocar Naves 
    @Override
    public void colocarNave(int idNave, int fila, int col, Orientacion orientacion) {
        colocarNaveUC.ejecutar(idJugadorLocal, idNave, fila, col, orientacion);
    }

    @Override
    public void retirarNave(int idNave) {
        retirarNaveUC.ejecutar(idJugadorLocal, idNave);
    }

    @Override
    public void confirmarTablero() {
        confirmarTableroUC.ejecutar(idJugadorLocal);
        sincronizarSiInicioLaPartida();
    }

    @Override
    public List<NaveDTO> getFlotaLocalDTO() {
        return partida.getFlota(idJugadorLocal);
    }

    @Override
    public void iniciarPartida() {
        iniciarUC.ejecutar(true);
    }

    @Override
    public void disparar(int fila, int col) {
        dispararUC.ejecutar(idJugadorLocal, fila, col);
    }

    @Override
    public void abandonarPartida() {
        rendirseUC.ejecutar(idJugadorLocal);
    }

    @Override
    public JugadorDTO getJugadorLocalDTO() {
        return DomainMapper.toJugadorDTO(partida.buscarJugadorPorId(idJugadorLocal));
    }

    @Override
    public JugadorDTO getJugadorRivalDTO() {
        Jugador local = partida.buscarJugadorPorId(idJugadorLocal);
        return DomainMapper.toJugadorDTO(partida.obtenerRival(local));
    }

    @Override
    public TableroDTO getTableroPropioDTO() {
        Jugador local = partida.buscarJugadorPorId(idJugadorLocal);
        return DomainMapper.toTableroDTO(local.getTableroPropio());
    }

    @Override
    public ResumenFlotaDTO getResumenFlotaRivalDTO() {
        Jugador local = partida.buscarJugadorPorId(idJugadorLocal);
        Jugador rival = partida.obtenerRival(local);
        return rival != null
                ? DomainMapper.toResumenFlotaDTO(rival.getTableroPropio().resumirFlota())
                : ResumenFlotaDTO.vacio();
    }
}
