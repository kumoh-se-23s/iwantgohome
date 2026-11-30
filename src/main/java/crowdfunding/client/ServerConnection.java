package crowdfunding.client;

import crowdfunding.protocol.Message;
import crowdfunding.protocol.MessageIO;
import crowdfunding.protocol.Protocol;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;

/**
 * 서버와의 TCP 연결 (클라이언트 쪽).
 *
 * 요청을 보낸 뒤 결과는 30초까지만 기다린다 (발표본: 클라이언트가 결과를 못 받으면 '서버 응답 없음' → 탈출).
 * 시간이 지나면 NoResponseException 을 던지고, ClientMain 이 연결을 정리한 뒤 처음 화면으로 돌아간다
 * (늦게 도착한 결과가 다음 요청의 결과로 잘못 읽히지 않도록 연결을 새로 맺는다).
 *
 * [담당] 클라이언트
 */
public class ServerConnection implements Closeable {

    /** 결과를 정해진 시간 안에 받지 못함 */
    public static class NoResponseException extends IOException {
        private static final long serialVersionUID = 1L;

        public NoResponseException() {
            super("서버 응답 없음 (" + Protocol.CLIENT_RESULT_WAIT_MILLIS / 1000 + "초)");
        }
    }

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;

    public ServerConnection(String host, int port) throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), 5_000);
        in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
    }

    public void send(Message message) throws IOException {
        MessageIO.write(out, message);
    }

    /** 결과(또는 ② 프로젝트 정보 요청)를 30초까지 기다린다 */
    public Message receive() throws IOException {
        socket.setSoTimeout(Protocol.CLIENT_RESULT_WAIT_MILLIS);
        try {
            return MessageIO.read(in);
        } catch (SocketTimeoutException e) {
            throw new NoResponseException();
        } finally {
            if (!socket.isClosed()) {
                socket.setSoTimeout(0);
            }
        }
    }

    /** 요청 하나를 보내고 결과 하나를 받는다 */
    public Message request(Message request) throws IOException {
        send(request);
        return receive();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
