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

                case PhoneEvent.MotionEvent m ->
                        new Thread(() -> {
                            try {
                                String tag = (m.burstId() != null && m.frameIndex() != null)
                                        ? "motion_" + m.burstId() + "_" + m.frameIndex() + "of" + m.totalFrames()
                                        : "motion";
                                images.saveBase64Jpeg(m.phoneId(), tag, m.imageBase64());

                                if (Integer.valueOf(1).equals(m.frameIndex())) {
                                    log.debug("Motion burst started [phone={}, burstId={}, score={}, locked={}]",
                                            m.phoneId(), m.burstId(), m.score(), m.locked());
                                }
                            } catch (RuntimeException e) {
                                log.error("Failed to save motion image [phone={}, burstId={}, frameIndex={}]",
                                        m.phoneId(), m.burstId(), m.frameIndex(), e);
                            }
                        }, "thread-image-motion").start();

                case PhoneEvent.Snapshot (var phoneId, var cmdId, var imageBase64) ->
                        new Thread(() -> {
                            try {
                                var file = images.saveBase64Jpeg(phoneId, "snap", imageBase64);
                                devices.completeAck(new PhoneEvent.Ack(cmdId, "OK", file));
                            } catch (RuntimeException e) {
                                log.error("Failed to save snapshot [phone={}, cmdId={}]", phoneId, cmdId, e);
                            }
                        }, "img-snap").start();
            }

        }
        catch (Exception e) {
            log.warn("Invalid WebSocket message [sessionId={}, payloadLength={}]",
                    session.getId(), json == null ? 0 : json.length(), e);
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
