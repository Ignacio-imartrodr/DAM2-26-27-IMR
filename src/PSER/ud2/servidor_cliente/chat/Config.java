package PSER.ud2.servidor_cliente.chat;

public class Config {
    private String apagar;
    private String fin;
    private int puerto;
    private String direcServer;

    public Config() {
        this.apagar = "shutdown";
        this.fin = "salir";
        this.puerto = 5000; // puerto Dinámico cualquiera
        this.direcServer = "localhost";
    }

    public Config(String apagar, String fin, int puerto, String direcServer) {
        this.apagar = apagar;
        this.fin = fin;
        this.puerto = puerto;
        this.direcServer = direcServer;
    }
    public void setApagar(String apagar) {
        this.apagar = apagar;
    }
    public void setFin(String fin) {
        this.fin = fin;
    }
    public void setPuerto(int puerto) {
        this.puerto = puerto;
    }
    public String getApagar() {
        return apagar;
    }
    public String getFin() {
        return fin;
    }
    public int getPuerto() {
        return puerto;
    }
    public String getDirecServer() {
        return direcServer;
    }
    public void setDirecServer(String direcServer) {
        this.direcServer = direcServer;
    }
}
