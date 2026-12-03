package PSER.ud2.servidor_cliente.sesiado;

import java.util.Map;
import java.util.Map.Entry;

public class Usuario {
    private String name;
    private Map<Servidor, Integer> numInicios;
    private String password;
    public Usuario(String name, String password) {
        this.name = name;
        this.password = password;
    }
    public Usuario(String name) {
        this.name = name;
        this.password = null;
    }

    public String getName() {
        return name;
    }
    
    public boolean setName(String name, String password) {
        if (this.password == password || (password != null && this.password.equals(password))) {
            this.name = name;
            return true;
        }
        return false;
    }

    public boolean setName(String name) {
        return setName(name, null);
    }

    public int getNumIniciosServidor(Servidor servidor) {
        return numInicios.getOrDefault(servidor, 0);
    }
    public synchronized int getNumIniciosTotales() {
        int inicios = 0;
        for (Entry<Servidor, Integer> entrada : numInicios.entrySet()) {
            inicios += numInicios.getOrDefault(entrada.getKey(), 0);
        }
        return inicios;
    }
    // TODO addInicios
    public void setNumInicios(Map<Servidor, Integer> numInicios) {
        this.numInicios = numInicios;
    }
    public String getPassword() {
        return password;
    }
    public boolean setPassword(String newPassword, String oldPassword) {
        if (this.password == oldPassword || (oldPassword != null && this.password.equals(oldPassword))) {
            this.password = newPassword;
            return true;
        }
        return false;
    }
}
