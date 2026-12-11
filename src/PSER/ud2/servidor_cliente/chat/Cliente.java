package PSER.ud2.servidor_cliente.chat;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.Scanner;

public class Cliente {
    private Usuario us;

    public Cliente(Usuario us) {
        if (us == null || us.getConfig() == null) {
            throw new IllegalArgumentException("El usuario y su configuración no pueden ser null");
        }
        this.us = us;
    }

    public Usuario getUs() {
        return us;
    }

    public Config getConfig() {
        return us.getConfig();
    }

    public void setConfig(Config conf) {
        us.setConfig(conf);
    }

    public void conectar() throws IOException {
        String mensaje = "";
        Scanner sc = new Scanner(System.in);
        //System.out.println("Introduzca el servidor:");
        //servidor = sc.nextLine();
        Socket socket = new Socket(getConfig().getDirecServer(), getConfig().getPuerto());
        ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
        ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
        // INDICAMOS QUIENES SOMOS Y VERIFICAMOS CONEXIÓN...
        out.writeObject(us);
        out.flush();
        String strRecibido = in.readUTF();
        boolean ConexionRechazada = strRecibido.split(":")[0].equals("0");
        System.out.println(strRecibido.split(":")[1]);
        while (!mensaje.equalsIgnoreCase(getConfig().getComand("FIN")) && !ConexionRechazada) {
            // ENVIAMOS ...
            System.out.print("Mensaje: ");
            mensaje = sc.nextLine();
            out.writeUTF(mensaje);
            out.flush();
            // RECIBIMOS ...
            strRecibido = in.readUTF();
            System.out.println(strRecibido);
        }
        
        Object obj = null;
        try {
            obj = in.readObject();
        } catch (ClassNotFoundException e){
            System.err.println("Objeto no reconocido, se esperaba el Usuario actualizado");
        } catch(IOException e) {
            e.printStackTrace();
        }

        if (obj != null && obj instanceof Usuario) {
            us = (Usuario) obj;
        }
        sc.close();
        socket.close();
    }
    
    public static void main(String[] args) throws IOException {
        Scanner sc = new Scanner(System.in);

        System.out.print("Nombre de usuario?: ");
        String nombre = sc.nextLine();
        
        System.out.print("Contraseña?: ");
        String password = sc.nextLine();
        password = password == "" ? null : password;

        Cliente c = new Cliente(new Usuario(nombre, password, new Config()));

        c.conectar();
        sc.close();
    }
}
