package org.example.device;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.websocket.Session;
import org.example.message.PhoneEvent;
import org.example.message.VmCommand;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public class InMemoryDeviceManager implements DeviceManager{

    private static final Logger log = LoggerFactory.getLogger(InMemoryDeviceManager.class);

    /** Maps a device ID (e.g., "oppo-f1") to its active WebSocket session. */
    private final ConcurrentHashMap<String, Session> devices = new ConcurrentHashMap<>();

    /** Reverse lookup from WebSocket session ID to device ID for cleanup on disconnect. */
    private final ConcurrentHashMap<String, String> sessionToDevice = new ConcurrentHashMap<>();

    /** Holds in-flight commands keyed by cmdId until an ACK arrives or times out. */
    private final ConcurrentHashMap<String, CompletableFuture<PhoneEvent.Ack>> pending = new ConcurrentHashMap<>();

    private final ObjectMapper mapper;

    public InMemoryDeviceManager(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void register(String phoneId, Session session) {
        devices.put(phoneId,session);
        sessionToDevice.put(session.getId(),phoneId);
        log.info("Device registered: {} with session id {}", phoneId, session.getId());
    }

    @Override
    public void unregister(Session session) {
        var phoneId = sessionToDevice.remove(session.getId());

        if (phoneId != null){
            devices.remove(phoneId,session);
            log.info("Device unregistered: {} with session id {}", phoneId, session.getId());
        }
    }

    @Override
    public List<String> listDevices() {
        return List.copyOf(devices.keySet());
    }

    @Override
    public CompletableFuture<PhoneEvent.Ack> sendCommand(String phoneId, VmCommand command) {
        Session curSession = devices.get(phoneId);
        if (curSession == null || !curSession.isOpen()) {
            return CompletableFuture.failedFuture(new IllegalStateException("Device offline: " + phoneId));
        }

        //Think of a CompletableFuture<Ack> as an empty ticket/promise:
        // "I don't have the phone's reply yet, but I'll fill this ticket in when the phone answers."
        CompletableFuture<PhoneEvent.Ack> completableFuture = new CompletableFuture<PhoneEvent.Ack>()
                .orTimeout(10, TimeUnit.SECONDS)
                .whenComplete((_, _) -> pending.remove(command.cmdId()));


        //Saves the empty box under the command's ID (e.g., "uuid-1" → future) so we can find it later when the phone replies.
        pending.put(command.cmdId(),completableFuture);

        //Send the command over WebSocket
        try {
            var commandAsJson = mapper.writeValueAsString(command);
            curSession.getBasicRemote().sendText(commandAsJson);

        } catch (IOException e) {
            pending.remove(command.cmdId());
            completableFuture.completeExceptionally(e);
        }
        return completableFuture;
    }

    @Override
    public void completeAck(PhoneEvent.Ack ack) {
       var future = pending.remove(ack.cmdId());
        if (future != null) {
            future.complete(ack);
        }

    }
}
