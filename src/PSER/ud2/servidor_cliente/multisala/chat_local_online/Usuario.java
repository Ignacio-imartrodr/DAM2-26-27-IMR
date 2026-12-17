package PSER.ud2.servidor_cliente.multisala.chat_local_online;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;

public class Usuario implements Serializable, Comparable<Usuario> {
    private Config conf;
    private String name;
    private Map<String, Integer> numInicios;
    private String password;
    
    public Usuario(String name, String password, Config conf) {
        if (name == null) {
            throw new IllegalArgumentException("El nombre no puede ser null");
        }
        this.name = name;
        this.password = password;
        this.conf = conf;
        numInicios = new HashMap<>();
    }
    public Usuario(String name, String password){
        this(name, password, null);
    }
    public Usuario(String name) {
        this(name, null);
    }

    public synchronized String getName() {
        return name;
    }
    
    public synchronized boolean setName(String name, String password) {
        if (name != null && Objects.equals(this.password, password)) {
            this.name = name;
            return true;
        }
        return false;
    }

    public synchronized Config getConfig() {
        return conf;
    }

    public synchronized void setConfig(Config conf) {
        this.conf = conf;
    }
    public boolean setName(String name) {
        return setName(name, null);
    }

    public synchronized int getNumIniciosServidor(String idServidor) {
        return numInicios.getOrDefault(idServidor, 0);
    }

    public synchronized int getNumIniciosTotales() {
        int inicios = 0;
        for (Entry<String, Integer> entrada : numInicios.entrySet()) {
            inicios += numInicios.getOrDefault(entrada.getKey(), 0);
        }
        return inicios;
    }
    
    public synchronized void addInicio(String idServidor) {
        numInicios.put(idServidor, numInicios.getOrDefault(idServidor, 0) + 1);
    }

    public synchronized String getPassword() {
        return password;
    }
    
    public synchronized boolean setPassword(String newPassword, String oldPassword) {
        if (Objects.equals(this.password, oldPassword)) {
            this.password = newPassword;
            return true;
        }
        return false;
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((name == null) ? 0 : name.hashCode());
        result = prime * result + ((password == null) ? 0 : password.hashCode());
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;
        Usuario other = (Usuario) obj;
        if (name == null) {
            if (other.name != null)
                return false;
        } else if (!name.equals(other.name))
            return false;
        if (password == null) {
            if (other.password != null)
                return false;
        } else if (!password.equals(other.password))
            return false;
        return true;
    }
    
    public int compareTo(Usuario u) {
        int compNombreNoCase = name.compareToIgnoreCase(u.name);
        if (compNombreNoCase != 0) {
            return compNombreNoCase;
        }

        int compInicios = Integer.compare(getNumIniciosTotales(), u.getNumIniciosTotales());
        if (compInicios != 0) {
            return compInicios;
        }
        
        return name.compareTo(u.name);
    }
    
}
