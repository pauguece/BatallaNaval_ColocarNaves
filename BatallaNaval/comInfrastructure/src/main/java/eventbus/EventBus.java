/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package eventbus;

import events.DomainEvent;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Bus de eventos en memoria. Permite que los componentes se comuniquen
 * publicando y suscribiéndose a eventos, sin conocerse entre sí. Los eventos se
 * entregan de forma síncrona en el hilo que los publica.
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class EventBus implements IEventPublisher, IEventSubscriber {

    /**
     * Suscriptores registrados, agrupados por tipo de evento.
     */
    private final Map<Class<? extends DomainEvent>, List<Consumer<? extends DomainEvent>>> subscribers = new ConcurrentHashMap<>();

    /**
     * Registra un listener que se ejecutará cada vez que se publique un evento
     * del tipo indicado.
     *
     * @param <T> tipo de evento
     * @param eventType clase del evento a escuchar
     * @param listener acción a ejecutar al recibir el evento
     */
    @Override
    public <T extends DomainEvent> void suscribir(Class<T> eventType, Consumer<T> listener) {
        subscribers.computeIfAbsent(eventType, k -> new CopyOnWriteArrayList<>()).add(listener);
    }

    /**
     * Entrega el evento a todos los suscriptores de su tipo. Si es
     * {@code null}, no hace nada.
     *
     * @param event evento a publicar
     */
    @Override
    @SuppressWarnings("unchecked")
    public void publicar(DomainEvent event) {
        if (event == null) {
            return;
        }
        List<Consumer<? extends DomainEvent>> list = subscribers.get(event.getClass());
        if (list != null) {
            for (Consumer<? extends DomainEvent> listener : list) {
                ((Consumer<DomainEvent>) listener).accept(event);
            }
        }
    }

}
