package com.kwonder.desktop;

import com.kwonder.PasswordManagerV2;

import javax.swing.*;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * 本机回环端口上的单实例协调：第二个 JVM 启动时通知第一个实例置顶并退出。
 */
public final class SingleInstanceActivator {

    private static final String TOKEN = "KWONDER_PW_SHOW";
    private static ServerSocket serverSocket;
    private static Thread acceptThread;

    private SingleInstanceActivator() {
    }

    /**
     * @return true 表示当前为主实例并已启动监听；false 表示已通知主实例，当前进程应退出
     */
    public static boolean tryAcquirePrimary(int port) {
        try {
            serverSocket = new ServerSocket(port, 8, InetAddress.getLoopbackAddress());
        } catch (IOException e) {
            notifyPrimary(port);
            return false;
        }
        acceptThread = new Thread(SingleInstanceActivator::acceptLoop, "pw-manager-single-instance");
        acceptThread.setDaemon(true);
        acceptThread.start();
        return true;
    }

    private static void acceptLoop() {
        while (serverSocket != null && !serverSocket.isClosed()) {
            try (Socket client = serverSocket.accept();
                 BufferedReader in = new BufferedReader(new InputStreamReader(
                         client.getInputStream(), StandardCharsets.UTF_8))) {
                String line = in.readLine();
                if (TOKEN.equals(line)) {
                    SwingUtilities.invokeLater(PasswordManagerV2::raiseToFrontIfRunning);
                }
            } catch (IOException ignored) {
                break;
            }
        }
    }

    private static void notifyPrimary(int port) {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            PrintWriter w = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            w.println(TOKEN);
        } catch (IOException ignored) {
            // 端口被其它程序占用或主实例已退出：静默忽略，允许本实例继续启动
        }
    }

    public static void shutdown() {
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
                // ignore
            }
            serverSocket = null;
        }
    }
}
