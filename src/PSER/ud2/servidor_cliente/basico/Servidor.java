package PSER.ud2.servidor_cliente.basico;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;

public class Servidor {
    static boolean apagar = false;
    static String APAGAR = "shutdown";
    static String FIN = "fin";
    static int puerto = 7; // puerto ECHO
    static ServerSocket serverSocket;
    public static void main(String[] args) throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(puerto)) {
            Thread escuchador;
            System.out.println("Servidor arriba");
            int nCliente = 1;
            while (!apagar) {
                try {
                    Socket socket = serverSocket.accept(); // Esperamos por un cliente
                    if (!apagar) {
                        escuchador = new InnerServidor("c" + nCliente++, socket);
                        escuchador.start();
                        //InnerServidor.run("c" + nCliente++, socket);
                    }
                } catch (IOException e) {
                    System.out.println("Servidor abajo");
                }
            }
        }
    }

    private final static class InnerServidor extends Thread {
        Socket socket;
        
        public InnerServidor(String name, Socket socket) {
            super(name);
            this.socket = socket;
        }

        @Override
        public void run() {
            run(getName(), socket);
        }

        public static void run(String nombre, Socket socket){
            SocketAddress clientAddress = socket.getRemoteSocketAddress();
            System.out.println("Ha conectado " + clientAddress);
            try (DataInputStream in = new DataInputStream(socket.getInputStream());
                DataOutputStream out = new DataOutputStream(socket.getOutputStream());) {
                boolean salir = false;
                while (!salir) {
                    String str = in.readUTF();
                    out.writeUTF(str);
                    if (str.equalsIgnoreCase(FIN))
                        salir = true;
                    else if (str.equalsIgnoreCase(APAGAR) && !serverSocket.isClosed()) {
                        apagar = true;
                        serverSocket.close();
                    } else {
                        System.out.println("Para cliente: " + nombre);
                        System.out.println("Servidor retransmite: " + str);
                        System.out.println("****************************");
                    }
                }
                socket.close();
            } catch (Exception e) { }
        } 
    }
}
