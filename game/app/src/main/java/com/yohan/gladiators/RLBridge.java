package com.yohan.gladiators;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * The "walkie-talkie" between Java (the game) and Python (the AI brain).
 *
 * Protocol (one line per message, space-separated):
 *   Python -> Java:  "RESET"
 *                    "STEP mx mz turn attack"   (mx, mz, turn are floats; attack is 0 or 1)
 *                    "QUIT"
 *   Java -> Python:  "OBS v0 v1 ... v13 reward done"   (16 tokens)
 *
 * One Python client at a time. The game step is driven by Python: Java waits
 * for a command, applies it, then sends the observation back.
 */
public class RLBridge {

    private ServerSocket server;
    private Socket client;
    private BufferedReader in;
    private PrintWriter out;

    /** Opens the port and waits (blocking) for the Python client to connect. */
    public void start(int port) throws IOException {
        server = new ServerSocket(port);
        System.out.println("[RLBridge] Listening on port " + port + " ... waiting for Python");
        client = server.accept();
        in  = new BufferedReader(new InputStreamReader(client.getInputStream()));
        out = new PrintWriter(client.getOutputStream(), true);
        System.out.println("[RLBridge] Python connected");
    }

    /** Reads one line from Python. Returns null if Python disconnects. */
    public String receive() throws IOException {
        return in.readLine();
    }

    /** Sends one line to Python. */
    public void send(String msg) {
        out.println(msg);
    }

    public void close() {
        try { if (client != null) client.close(); } catch (IOException e) { /* ignore */ }
        try { if (server != null) server.close(); } catch (IOException e) { /* ignore */ }
    }
}
