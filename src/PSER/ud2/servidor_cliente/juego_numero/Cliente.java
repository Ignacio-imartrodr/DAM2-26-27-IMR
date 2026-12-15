package PSER.ud2.servidor_cliente.juego_numero;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.Scanner;

public class Cliente {
    private Usuario us;
    private Config conf;

    public Cliente(Usuario us, Config conf) {
        this.us = us;
        this.conf = conf;
    }

    public Usuario getUs() {
        return us;
    }

    public Config getConf() {
        return conf;
    }


    public void conectar() throws IOException, ClassNotFoundException {
        //TODO implementar MensajeProtocolo
        Scanner sc = new Scanner(System.in);
        //System.out.println("Introduzca el servidor:");
        //servidor = sc.nextLine();
        Socket socket = new Socket(conf.getDirecServer(), conf.getPuerto());
        ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
        ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
        // INDICAMOS QUIENES SOMOS Y VERIFICAMOS CONEXIÓN...
        out.writeObject(new MensajeProtocolo(MensajeProtocolo.Tipo.LOGIN, null, null, us));
        out.flush();

        boolean conexionRechazada = true;

        MensajeProtocolo msjRecibido = leer(in);
        if (msjRecibido.tipo().equals(MensajeProtocolo.Tipo.LOGIN_ACCEPTED)) {
            System.out.println(msjRecibido.contenido() == null ? "Conexión establecida" : msjRecibido.contenido());
            conexionRechazada = false;
        } else if (msjRecibido.tipo().equals(MensajeProtocolo.Tipo.LOGIN_REJECTED)) {
            System.out.println(msjRecibido.contenido() == null ? "Conexión rechazada por motivo desconocido" : msjRecibido.contenido());
        } else {
            System.out.println("Mensaje de tipo inesperado" + (msjRecibido.contenido() == null ? "" : (": " + msjRecibido.contenido())));
        }

        String mensaje = "";
        while (!mensaje.equalsIgnoreCase(conf.getComand("FIN")) && !conexionRechazada) {
            // ENVIAMOS ...
            System.out.print("Mensaje: ");
            mensaje = sc.nextLine();
            enviar(out, MensajeProtocolo.text(MensajeProtocolo.Tipo.MESSAGE, mensaje));
            // RECIBIMOS ...
            msjRecibido = leer(in);
            if (msjRecibido.tipo().equals(MensajeProtocolo.Tipo.MESSAGE_ACK)) {
                System.out.println(msjRecibido.contenido() == null ? "" : msjRecibido.contenido());
            } else if (msjRecibido.tipo().equals(MensajeProtocolo.Tipo.LOGIN_REJECTED)) {
                System.out.println(msjRecibido.contenido() == null ? "Conexión rechazada por motivo desconocido" : msjRecibido.contenido());
                conexionRechazada = true;
            } else {
                System.out.println("Mensaje de tipo inesperado, " + msjRecibido.tipo() + (msjRecibido.contenido() == null ? "" : (": " + msjRecibido.contenido())));
            }
            System.out.println("**************************************");
        }
        
        msjRecibido = leer(in);
        if (msjRecibido.tipo().equals(MensajeProtocolo.Tipo.SESSION_CLOSED)) {
            if (msjRecibido.usuario() != null) {
                us = msjRecibido.usuario();
            } else {
                System.err.println("Error con el mensaje de cierre de sesión, usuario no incluido");
            }
        } else {
            System.out.println("Mensaje de tipo inesperado, " + msjRecibido.tipo() + (msjRecibido.contenido() == null ? "" : (": " + msjRecibido.contenido())));
        }

        sc.close();
        socket.close();
    }

    private static MensajeProtocolo leer(ObjectInputStream in) throws IOException, ClassNotFoundException {
        Object recibido = in.readObject();
        if (!(recibido instanceof MensajeProtocolo mensaje)) {
            throw new IOException("Tipo de mensaje de protocolo no válido.");
        }
        return mensaje;
    }

    private static void enviar(ObjectOutputStream out, MensajeProtocolo mensaje) throws IOException {
        out.writeObject(mensaje);
        out.flush();
        out.reset();
    }
    
    public static void main(String[] args) throws IOException {
        Scanner sc = new Scanner(System.in);

        System.out.print("Nombre de usuario?: ");
        String nombre = sc.nextLine();
        
        System.out.print("Contraseña?: ");
        String password = sc.nextLine();
        password = password == "" ? null : password;

        Cliente c = new Cliente(new Usuario(nombre, password), new Config());

        try {
            c.conectar();
        } catch (ClassNotFoundException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
        sc.close();
    }
}
