package org.example;

import org.example.device.DeviceManager;
import org.example.device.InMemoryDeviceManager;
import org.example.server.JettyServer;
import org.example.storage.DiskImageStore;
import org.example.storage.ImageStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Path;

public class App {
    private final static Logger log=LoggerFactory.getLogger(App.class);

    private static final int PORT = 8090;

    public static void main(String[] args) throws Exception {
        var mapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false).setDefaultPropertyInclusion(JsonInclude.Include.NON_NULL);

        DeviceManager devices = new InMemoryDeviceManager(mapper);
        ImageStore images = new DiskImageStore(Path.of("data/snapshots"));

        var jetty = new JettyServer(PORT, devices, images, mapper);
        jetty.start();
        jetty.join();
    }
}

