package com.localservice;

import com.localservice.server.LocalServiceServer;

/** Starts the Local Service Connect website. */
public class Main {
    public static void main(String[] args) {
        try {
            LocalServiceServer server = new LocalServiceServer(readPort());
            server.start();
        } catch (IllegalArgumentException | IllegalStateException exception) {
            System.err.println("Configuration error: " + exception.getMessage());
            System.exit(1);
        }
    }

    private static int readPort() {
        String configuredPort = System.getenv("PORT");
        if (configuredPort == null || configuredPort.trim().isEmpty()) {
            return 8080;
        }

        try {
            int port = Integer.parseInt(configuredPort.trim());
            if (port < 1 || port > 65535) {
                throw new NumberFormatException();
            }
            return port;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("PORT must be a number from 1 to 65535.");
        }
    }
}
