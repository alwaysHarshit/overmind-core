package org.example.message;


import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.util.Map;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = PhoneEvent.Register.class, name = "REGISTER"),
        @JsonSubTypes.Type(value = PhoneEvent.Ack.class, name = "ACK"),
        @JsonSubTypes.Type(value = PhoneEvent.MotionEvent.class, name = "MOTION_EVENT"),
        @JsonSubTypes.Type(value = PhoneEvent.Snapshot.class, name = "SNAPSHOT")
})
public sealed interface PhoneEvent
permits PhoneEvent.Register,
        PhoneEvent.Ack,
        PhoneEvent.MotionEvent,
        PhoneEvent.Snapshot {

    record Register(String phoneId) implements PhoneEvent{}

    record Ack(String cmdId, String status, String message) implements PhoneEvent {}

    record MotionEvent(
            String phoneId,
            String imageBase64,
            Double score,
            String burstId,
            Integer frameIndex,
            Integer totalFrames,
            Boolean locked,
            Map<String, Object> params
    ) implements PhoneEvent {}

    record Snapshot(String phoneId, String cmdId, String imageBase64) implements PhoneEvent{}

}
