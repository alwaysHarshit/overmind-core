package org.example.api;


import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.device.DeviceManager;
import org.example.message.VmCommand;
import org.example.storage.ImageStore;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;

/**
 * HTTP REST servlet exposing control and inspection endpoints:
 * <ul>
 *     <li>{@code GET /nodes} — list connected device IDs</li>
 *     <li>{@code POST /nodes/{id}/cmd} — send a command and wait for its ACK</li>
 *     <li>{@code GET /snapshots} — list recent saved JPEG filenames</li>
 *     <li>{@code GET /snapshots/{file}} — serve a saved JPEG image</li>
 * </ul>
 */
public final class ControlServlet extends HttpServlet {
    private final DeviceManager devices;
    private final ImageStore images;
    private final ObjectMapper mapper;

    private record CommandRequest(String action, Map<String, Object> params) {}

    public ControlServlet(DeviceManager devices, ImageStore images, ObjectMapper mapper) {
        this.devices = devices;
        this.images = images;
        this.mapper = mapper;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {

        addCors(resp);
        var path = req.getRequestURI();

        switch (path) {
            case "/nodes" -> writeJson(resp, 200, devices.listDevices());
            case "/snapshots" -> writeJson(resp, 200, images.listRecent(50));
            default -> {
                if (path.startsWith("/snapshots/")) {
                    var file = path.substring("/snapshots/".length());
                    var resolved = images.resolve(file);
                    if (resolved.isPresent()) {
                        resp.setContentType("image/jpeg");
                        Files.copy(resolved.get(), resp.getOutputStream());
                    } else {
                        resp.setStatus(404);
                    }
                } else {
                    resp.setStatus(404);
                }
            }
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {

        addCors(resp);

        var parts = req.getRequestURI().split("/");
        // Expects /nodes/{id}/cmd
        if (parts.length == 4 && "nodes".equals(parts[1]) && "cmd".equals(parts[3])) {
            var nodeId = parts[2];
            var body = mapper.readValue(req.getInputStream(), CommandRequest.class);
            var cmd = VmCommand.of(body.action(), body.params());

            try {
                var ack = devices.sendCommand(nodeId, cmd).join();
                writeJson(resp, 200, ack);
            }
            catch (Exception e) {
            var msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            writeJson(resp, 504, Map.of("error", msg));
        }
        } else {
            resp.setStatus(404);
        }
    }

    private void addCors(HttpServletResponse resp) {
        resp.setHeader("Access-Control-Allow-Origin", "*");
        resp.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        resp.setHeader("Access-Control-Allow-Headers", "Content-Type");
    }

    @Override
    protected void doOptions(HttpServletRequest req, HttpServletResponse resp) {
        addCors(resp);
        resp.setStatus(204);
    }

    private void writeJson(HttpServletResponse resp, int status, Object body) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json");
        mapper.writeValue(resp.getOutputStream(), body);
    }
}