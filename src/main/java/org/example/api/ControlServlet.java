package org.example.api;


import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.device.DeviceManager;
import org.example.message.PhoneEvent;
import org.example.message.VmCommand;
import org.example.storage.ImageStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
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
    private static final Logger log = LoggerFactory.getLogger(ControlServlet.class);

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
            case "/bursts" -> writeJson(resp, 200, listBursts());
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
                }
                else if (path.startsWith("/bursts/")) {
                    var burstId = path.substring("/bursts/".length());
                    var frames = getBurstFrames(burstId);
                    if (frames.isEmpty()) {
                        resp.setStatus(404);
                    } else {
                        writeJson(resp, 200, Map.of(
                                "burstId", burstId,
                                "count", frames.size(),
                                "intervalMs", 500,
                                "frames", frames
                        ));
                    }
                }else {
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
            long startedAt = System.nanoTime();

            PhoneEvent.Ack ack;
            try {
                ack = devices.sendCommand(nodeId, cmd).join();
            }
            catch (Exception e) {
                long durationMs = (System.nanoTime() - startedAt) / 1_000_000;
                var msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                log.warn("HTTP command failed [path={}, status=504, node={}, cmdId={}, action={}, durationMs={}]",
                        req.getRequestURI(), nodeId, cmd.cmdId(), cmd.action(), durationMs, e);
                writeJson(resp, 504, Map.of("error", msg));
                return;
            }
            long durationMs = (System.nanoTime() - startedAt) / 1_000_000;
            log.info("HTTP command acknowledged [path={}, status=200, node={}, cmdId={}, action={}, ackStatus={}, durationMs={}]",
                    req.getRequestURI(), nodeId, cmd.cmdId(), cmd.action(), ack.status(), durationMs);
            writeJson(resp, 200, ack);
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


    private List<Map<String, Object>>  listBursts() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String f : images.listRecent(500)) {
            String id = extractBurstId(f);
            if (id != null) {
                counts.merge(id, 1, Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .map(e -> Map.<String, Object>of("burstId", e.getKey(), "frames", e.getValue()))
                .toList();
    }

    private List<String> getBurstFrames(String burstId) {
        return images.listRecent(500).stream()
                .filter(f -> f.contains("_motion_" + burstId + "_"))
                .sorted(Comparator.comparingInt(this::extractFrameIndex))
                .toList();
    }

    private String extractBurstId(String name) {
        int marker = name.indexOf("_motion_");
        if (marker == -1) return null;
        String[] parts = name.substring(marker + 8).split("_");
        return parts.length >= 2 ? parts[0] : null;
    }

    private int extractFrameIndex(String name) {
        int marker = name.indexOf("_motion_");
        if (marker == -1) return 0;
        String[] parts = name.substring(marker + 8).split("_");
        if (parts.length < 2) return 0;
        return Integer.parseInt(parts[1].split("of")[0]);
    }
}