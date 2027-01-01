package org.example.server;


import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.websocket.server.ServerEndpointConfig;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.ee10.websocket.jakarta.server.config.JakartaWebSocketServletContainerInitializer;
import org.eclipse.jetty.server.Server;
import org.example.api.ControlServlet;
import org.example.api.PhoneWebSocket;
import org.example.device.DeviceManager;
import org.example.storage.ImageStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Configures and runs the Embedded Jetty 12 server hosting both
 * {@link ControlServlet} and {@link PhoneWebSocket}.
 */
public final class JettyServer {
    private static final Logger log = LoggerFactory.getLogger(JettyServer.class);

    private static final int MAX_TEXT_BUFFER_BYTES = 5 * 1024 * 1024; // 5 MB for Base64 JPEGs
    private static final long IDLE_TIMEOUT_MS = 120_000L;             // 2 min idle timeout

    private final Server server;

    public JettyServer(int port, DeviceManager devices, ImageStore images, ObjectMapper mapper) {
        var context = new ServletContextHandler(ServletContextHandler.SESSIONS);
        context.setContextPath("/");
        context.addServlet(
                new ServletHolder(new ControlServlet(devices, images, mapper)),
                "/*"
        );

        JakartaWebSocketServletContainerInitializer.configure(context, (_, container) -> {
            container.setDefaultMaxTextMessageBufferSize(MAX_TEXT_BUFFER_BYTES);
            container.setDefaultMaxSessionIdleTimeout(IDLE_TIMEOUT_MS);

            var config = ServerEndpointConfig.Builder
                    .create(PhoneWebSocket.class, "/ws/nodes")
                    .configurator(new ServerEndpointConfig.Configurator() {
                        @Override
                        @SuppressWarnings("unchecked")
                        public <T> T getEndpointInstance(Class<T> endpointClass) {
                            return (T) new PhoneWebSocket(devices, images, mapper);
                        }
                    })
                    .build();
            container.addEndpoint(config);
        });

        this.server = new Server(port);
        this.server.setHandler(context);
        this.server.setStopAtShutdown(true);
    }

    public void start() throws Exception {
        server.start();
        log.info("Overmind server started on port {} (WS: /ws/nodes)", server.getURI().getPort());
    }

    public void join() throws InterruptedException {
        server.join();
    }

    public void stop() throws Exception {
        server.stop();
    }
}