package org.example.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.websocket.*;
import org.example.device.DeviceManager;
import org.example.message.PhoneEvent;
import org.example.storage.ImageStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PhoneWebSocket extends Endpoint {
    private static final Logger log = LoggerFactory.getLogger(PhoneWebSocket.class);

    private final DeviceManager devices;
    private final ImageStore images;
    private final ObjectMapper mapper;

    public PhoneWebSocket(DeviceManager devices, ImageStore images, ObjectMapper mapper) {
        this.devices = devices;
        this.images = images;
        this.mapper = mapper;
    }


    @OnMessage
    public void onMessage(String json, Session session) {
        try {
            var event = mapper.readValue(json, PhoneEvent.class);

            switch (event){
                case PhoneEvent.Register(var phoneId) ->
                        devices.register(phoneId,session);

                case PhoneEvent.Ack  ack ->
                        devices.completeAck(ack);

                case PhoneEvent.MotionEvent(var phoneId, var imageBase64) ->
                        new Thread(
                                ()-> images.saveBase64Jpeg(phoneId,"motion",imageBase64),
                                "thread-image-motion"
                        ).start();

                case PhoneEvent.Snapshot (var phoneId, var cmdId, var imageBase64) ->
                        new Thread(() -> {
                            var file = images.saveBase64Jpeg(phoneId, "snap", imageBase64);
                            devices.completeAck(new PhoneEvent.Ack(cmdId, "OK", file));
                        }, "img-snap").start();
            }

        }
        catch (Exception e) {
            log.warn("Invalid WebSocket message. payload={}", json, e);
        }
    }

    @OnClose
    public void onClose(Session session) {
        devices.unregister(session);
    }

    @Override
    public void onOpen(Session session, EndpointConfig config) {
        session.addMessageHandler(String.class, (MessageHandler.Whole<String>) json -> onMessage(json, session));
    }
}
