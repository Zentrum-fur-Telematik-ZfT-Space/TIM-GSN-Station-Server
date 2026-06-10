/*
 * @(#)EventHandler.java 1.1 2026/01/14
 * 
 * Copyright (C) 2025 Zentrum für Telematik e.V.
 *
 * This file is part of the TIM-GSN Station Server.
 *
 * The TIM-GSN Station Server is free software: you can redistribute it and/or
 * modify it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at your
 * option) any later version.
 *
 * The TIM-GSN Station Server is distributed in the hope that it will be useful
 * and enable collaboration, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with
 * the TIM-GSN Station Server. If not, see <https://www.gnu.org/licenses/>.
 */
package data.eventinterfaces;

/**
 * Functional interface for handling events with an associated context.
 * <p>
 * This interface provides a generic callback mechanism for responding to events
 * in the system. Each event carries a context object of type {@code T} that
 * provides relevant information about the event to the handler.
 * <p>
 * As a functional interface with a single abstract method, {@code EventHandler}
 * can be implemented using lambda expressions or method references, making it
 * convenient for inline event handling:
 * 
 * <pre>{@code
 * EventHandler<String> handler = message -> System.out.println("Event: " + message);
 * 
 * // Or with method reference
 * EventHandler<SessionData> sessionHandler = this::processSession;
 * }</pre>
 * <p>
 * <strong>Usage Patterns:</strong>
 * <ul>
 * <li>Registering callbacks for observable properties or collections</li>
 * <li>Implementing event-driven architectures</li>
 * <li>Responding to state changes in domain objects</li>
 * <li>Handling asynchronous notifications</li>
 * </ul>
 * <p>
 * <strong>Thread Safety:</strong> Implementations should be prepared to handle
 * invocations on any thread, depending on the event source's threading model.
 * If the handler performs UI updates or accesses shared state, appropriate
 * synchronization or thread dispatch mechanisms should be used.
 * <p>
 * <strong>Exception Handling:</strong> Implementations should generally not
 * throw checked exceptions from {@link #onEventOccurred(Object)}. Unchecked
 * exceptions thrown by handlers may prevent other handlers from being notified,
 * depending on the event dispatcher's implementation.
 *
 * @param <T> the type of the event context passed to the handler; may be
 *            {@code Void} for events that carry no context information
 * @see ArrayEvent
 * @see ObservableValue
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface EventHandler<T> {

    /**
     * Invoked when an event occurs.
     * <p>
     * This method is called by the event source to notify the handler that an event
     * of interest has occurred. The context parameter provides event-specific
     * information that the handler can use to respond appropriately.
     * <p>
     * Implementations should:
     * <ul>
     * <li>Execute quickly to avoid blocking the event dispatch thread</li>
     * <li>Avoid throwing exceptions, as they may disrupt other handlers</li>
     * <li>Use thread-safe operations if modifying shared state</li>
     * <li>Consider dispatching long-running operations to background threads</li>
     * </ul>
     * <p>
     * The timing and frequency of invocations depend entirely on the event source.
     * Handlers should not make assumptions about invocation patterns unless
     * specified by the event source's contract.
     *
     * @param context the event-specific context information; may be {@code null} if
     *                the event carries no meaningful context or if the event type
     *                uses {@code Void} as the context type
     * @throws RuntimeException implementations may throw unchecked exceptions,
     *                          though this may prevent other handlers from being
     *                          notified depending on the event dispatcher
     */
    public void onEventOccurred(T context);
}