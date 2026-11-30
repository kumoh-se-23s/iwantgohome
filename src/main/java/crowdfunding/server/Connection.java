package crowdfunding.server;

import crowdfunding.protocol.Message;
import crowdfunding.protocol.MessageIO;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;

/**
 * 클라이언트 한 명과의 TCP 연결 (서버 쪽).
 * 메시지 단위로 보내고 받는다. 받을 때 기다릴 시간(timeout)을 정할 수 있다.
 *
 * [담당] 서버
 */
public class Connection implements Closeable {

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;

    public Connection(Socket socket) throws IOException {
        this.socket = socket;
        this.in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        this.out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
    }

    public void send(Message message) throws IOException {
        MessageIO.write(out, message);
    }

    /** 메시지가 올 때까지 계속 기다린다 */
    public Message receive() throws IOException {
        return MessageIO.read(in);
    }

    /**
     * timeoutMillis 동안만 기다린다. 시간이 지나면 SocketTimeoutException.
     * (발표본: 서버는 ② 프로젝트 정보 요청 후 300초 동안 ③ 정보 응답을 기다린다)
     */
    public Message receive(int timeoutMillis) throws IOException {
        socket.setSoTimeout(timeoutMillis);
        try {
            return MessageIO.read(in);
        } finally {
            socket.setSoTimeout(0);   // 다시 무한 대기 (평소 메뉴 요청은 사용자가 고르는 동안 기다린다)
        }
    }

    public String remoteAddress() {
        return socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
