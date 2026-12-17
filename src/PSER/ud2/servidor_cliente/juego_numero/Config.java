package PSER.ud2.servidor_cliente.juego_numero;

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

    public Config() {
        this(5000 /* puerto Dinámico cualquiera */, "localhost");
    }

    public Config(int puerto, String direcServer) {
        this("shutdown", "salir", puerto /* puerto Dinámico cualquiera */, direcServer, '/');
    }

    public Config(String comandApagar, String comandFin, int puerto, String direcServer, char indicador) {
        this.INDICADOR = indicador;
        this.puerto = puerto;
        this.direcServer = direcServer;
        this.comandos = new HashMap<>(2);
        if (!addComand(new Comando("APAGAR", comandApagar), new Comando("FIN", comandFin))) {
            throw new IllegalArgumentException("Los valores de comando no pueden ser null");
        }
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

    public List<Comando> getComands() {
        List<Comando> resultado = new ArrayList<>(comandos.size());
        comandos.forEach((k, v) -> resultado.add(new Comando(k, v)));
        return resultado;
    }

    public boolean isSavedComand(String texto){
        texto = texto != null ? texto.trim() : null;
        if (texto != null && texto.startsWith(String.valueOf(INDICADOR)) && comandos.containsValue(texto)) {
            return true;
        }
        return false;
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