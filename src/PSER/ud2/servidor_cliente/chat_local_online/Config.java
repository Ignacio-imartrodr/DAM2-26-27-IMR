package PSER.ud2.servidor_cliente.chat_local_online;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Config implements Serializable {
    private final char INDICADOR;
    private Map<String, String> comandos;
    private int puerto;
    private String direcServer;
    private String ip;
        
    public Config(String ip) throws IOException {
        this("shutdown", "salir", 5000 /*puerto Dinámico cualquiera*/, "localhost", '/', ip);
    }

    public Config(String comandApagar, String comandFin, int puerto, String direcServer, char indicador, String ip) {
        if (ip == null) {
            throw new IllegalArgumentException("La ip no puede ser null");
        }
        this.INDICADOR = indicador;
        this.puerto = puerto;
        this.direcServer = direcServer;
        this.ip = ip;
        this.comandos = new HashMap<>(2);
        if (!addComand(new Comando("APAGAR", comandApagar), new Comando("FIN", comandFin))) {
            throw new IllegalArgumentException("Los valores de comando no pueden ser null");
        }
    }

    public char getINDICADOR() {
        return INDICADOR;
    }

    public String getIp() {
        return ip;
    }

    public boolean addComand(Comando... comandos) {
        if (comandos == null) {
            return false;
        }

        Map<String, String> copia = new HashMap<>(this.comandos);
        for (Comando c : comandos) {
            if (c == null || copia.containsKey(c.nombre())) {
                return false;
            }
            copia.put(c.nombre(), INDICADOR + c.firma().toLowerCase(Locale.ROOT));
        }

        this.comandos = copia;
        return true;
    }

    public boolean setComand(Comando comando) {
        if (comando == null || comando.firma() == null || comando.nombre() == null) {
            return false;
        }
        return comandos.replace(comando.nombre().toUpperCase(Locale.ROOT),
                INDICADOR + comando.firma().toLowerCase(Locale.ROOT)) != null;
    }

    public String getComand(String nombre) {
        return comandos.get(nombre.toUpperCase(Locale.ROOT));
    }

    public List<Comando> getComands(){
        List<Comando> resultado = new ArrayList<>(comandos.size()); 
        comandos.forEach((k,v) -> resultado.add(new Comando(k, v)));
        return resultado;
    }

    public void setPuerto(int puerto) {
        this.puerto = puerto;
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
