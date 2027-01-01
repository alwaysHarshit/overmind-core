package org.example.device;

import jakarta.websocket.Session;
import org.example.message.PhoneEvent;
import org.example.message.VmCommand;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public interface DeviceManager {
    void register(String nodeId, Session session);
    void unregister(Session session);
    List<String> listDevices();
    CompletableFuture<PhoneEvent.Ack> sendCommand(String nodeId, VmCommand command);
    void completeAck(PhoneEvent.Ack ack);
}
