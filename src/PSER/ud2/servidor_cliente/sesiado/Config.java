package PSER.ud2.servidor_cliente.sesiado;

public class Config {
    private String apagar ;
    private String fin;
    private int puerto;

    public Config() {
        this.apagar = "shutdown";
        this.fin = "fin";
        this.puerto = 55555; // puerto Dinámico cualquiera
    }

    public Config(String apagar, String fin, int puerto) {
        this.apagar = apagar;
        this.fin = fin;
        this.puerto = puerto;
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
    
}
