package com.fatkey.proxyshare;

import android.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProxyServer {
    private static final String TAG = "ProxyServer";
    private final ExecutorService threadPool = Executors.newFixedThreadPool(20);
    private ServerSocket serverSocket;
    private boolean running = false;
    private final int port;
    private int activeConnections = 0;
    private ProxyCallback callback;

    public interface ProxyCallback {
        void onConnectionCountChanged(int count);
        void onError(String message);
    }

    public ProxyServer(int port) { this.port = port; }
    public void setCallback(ProxyCallback cb) { this.callback = cb; }

    public void start() throws IOException {
        serverSocket = new ServerSocket();
        serverSocket.setReuseAddress(true);
        serverSocket.bind(new InetSocketAddress(port));
        running = true;
        Thread t = new Thread(() -> {
            while (running) {
                try {
                    Socket client = serverSocket.accept();
                    threadPool.execute(() -> handleClient(client));
                } catch (IOException e) { if (running) Log.e(TAG, e.getMessage()); }
            }
        });
        t.setDaemon(true);
        t.start();
        Log.d(TAG, "Proxy started on port " + port);
    }

    public void stop() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException e) {}
        threadPool.shutdownNow();
    }

    public boolean isRunning() { return running; }

    private void handleClient(Socket client) {
        inc();
        try {
            client.setSoTimeout(30000);
            InputStream in = client.getInputStream();
            OutputStream out = client.getOutputStream();
            String line = readLine(in);
            if (line == null || line.isEmpty()) return;
            if (line.startsWith("CONNECT")) {
                handleTunnel(line, client, in, out);
            } else {
                handleHttp(line, in, out);
            }
        } catch (IOException e) { Log.d(TAG, "Client: " + e.getMessage()); }
        finally { try { client.close(); } catch (IOException e) {} dec(); }
    }

    private void handleTunnel(String firstLine, Socket client, InputStream in, OutputStream out) throws IOException {
        String[] parts = firstLine.split(" ");
        if (parts.length < 2) return;
        String[] hp = parts[1].split(":");
        String host = hp[0];
        int port = hp.length > 1 ? Integer.parseInt(hp[1]) : 443;
        readHeaders(in);
        Socket target = new Socket();
        target.connect(new InetSocketAddress(host, port), 10000);
        target.setSoTimeout(30000);
        out.write("HTTP/1.1 200 Connection Established\r\n\r\n".getBytes());
        out.flush();
        relay(client, target);
    }

    private void handleHttp(String firstLine, InputStream in, OutputStream out) throws IOException {
        String[] parts = firstLine.split(" ");
        if (parts.length < 2) return;
        String url = parts[1];
        String method = parts[0];
        String version = parts.length > 2 ? parts[2] : "HTTP/1.1";
        if (url.startsWith("http://")) url = url.substring(7);
        int slash = url.indexOf('/');
        String hostPort = slash == -1 ? url : url.substring(0, slash);
        String path = slash == -1 ? "/" : url.substring(slash);
        String host; int port = 80;
        if (hostPort.contains(":")) { String[] hp = hostPort.split(":"); host = hp[0]; port = Integer.parseInt(hp[1]); }
        else { host = hostPort; }
        StringBuilder headers = new StringBuilder();
        String line;
        while (!(line = readLine(in)).isEmpty()) {
            if (!line.toLowerCase().startsWith("proxy-connection")) headers.append(line).append("\r\n");
        }
        Socket target = new Socket();
        target.connect(new InetSocketAddress(host, port), 10000);
        target.setSoTimeout(30000);
        OutputStream tout = target.getOutputStream();
        tout.write((method + " " + path + " " + version + "\r\n").getBytes());
        tout.write(headers.toString().getBytes());
        tout.write("\r\n".getBytes());
        int avail = in.available();
        if (avail > 0) { byte[] buf = new byte[avail]; int n = in.read(buf); if (n > 0) tout.write(buf, 0, n); }
        tout.flush();
        pipeAll(target.getInputStream(), out);
        target.close();
    }

    private void relay(Socket a, Socket b) {
        Thread t1 = new Thread(() -> { try { pipeAll(a.getInputStream(), b.getOutputStream()); } catch (IOException e) {} finally { try { b.close(); } catch (IOException e) {} } });
        Thread t2 = new Thread(() -> { try { pipeAll(b.getInputStream(), a.getOutputStream()); } catch (IOException e) {} finally { try { a.close(); } catch (IOException e) {} } });
        t1.setDaemon(true); t2.setDaemon(true); t1.start(); t2.start();
        try { t1.join(); t2.join(); } catch (InterruptedException e) {}
    }

    private void pipeAll(InputStream src, OutputStream dst) throws IOException {
        byte[] buf = new byte[8192]; int n;
        while ((n = src.read(buf)) != -1) { dst.write(buf, 0, n); dst.flush(); }
    }

    private String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder(); int c;
        while ((c = in.read()) != -1) { if (c == '\n') break; if (c != '\r') sb.append((char) c); }
        return sb.toString();
    }

    private void readHeaders(InputStream in) throws IOException {
        String line; while (!(line = readLine(in)).isEmpty()) {}
    }

    private synchronized void inc() { activeConnections++; if (callback != null) callback.onConnectionCountChanged(activeConnections); }
    private synchronized void dec() { activeConnections--; if (callback != null) callback.onConnectionCountChanged(activeConnections); }
}
