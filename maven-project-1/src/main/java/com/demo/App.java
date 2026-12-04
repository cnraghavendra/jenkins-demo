package com.demo;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;

public class App {

    public static void main(String[] args) throws Exception {

        HttpServer server =
            HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/", exchange -> {

            String response =
                "Hello from Jenkins Kubernetes Project!";

            exchange.sendResponseHeaders(
                200, response.getBytes().length
            );

            exchange.getResponseBody().write(
                response.getBytes()
            );

            exchange.close();
        });

        server.start();

        System.out.println("Application started on port 8080");
    }
}
