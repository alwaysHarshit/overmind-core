package org.example.message;

import java.util.Map;
import java.util.UUID;

public record VmCommand(String cmdId,
                        String action,
                        Map<String,Object> params) {

    //helper** — Auto-generates a random UUID for `cmdId` and safely turns `null` params into an immutable empty map (`Map.of()`),
    // so callers don't have to worry about `NullPointerException`s[cite: 1].
    public static VmCommand of(String action, Map<String, Object> params){
        return  new VmCommand(
                UUID.randomUUID().toString(),
                action,
                params ==null ? Map.of() : params
        );
    }
}
