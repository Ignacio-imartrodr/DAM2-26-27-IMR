package PSER.ud2.servidor_cliente.juego_numero;

import java.util.Random;

/**
 * Realice una aplicación programando los sockets TCP adecuados para conectar
 * contra un servidor para jugar a “Adivinar el nº” generado aleatoriamente
 * entre 0 y MAX_NUM.
 * 
 * El juego consiste en que se conectan los clientes y van introduciendo números
 * hasta que uno de ellos lo acierta. Y ahí acaba el juego, desconectándose los
 * clientes.
 * 
 * El servidor contestará informando si el n.º introducido es menor, mayor o
 * igual (y ha ganado).
 * 
 * El juego empieza cuando, habiendo al menos MIN_CLIENTES=2, uno de ellos
 * introduce el primer n.º. A partir de ahí ya no se podrá unir nadie hasta que
 * acabe el juego y pueda empezar otro nuevo.
 * 
 * El cliente que mete un n.º ya no podrá volver a introducir otro n.º (puede
 * hacerlo pero el servidor le informará de que no se tiene en cuenta) mientras
 * no haya otro cliente que aún no lo haya metido.
 * 
 * Es decir, un cliente puede jugar si alguno de los otros jugadores tiene una
 * jugada más (alguno ya ha empezado la siguiente jugada) o si todo el resto
 * tienen sus mismas jugadas (inicia la siguiente jugada)
 * 
 * AdivinaNum
 */
public class AdivinaNum {
    private final static int NUM_MAX = 100;
    private final static int MIN_JUGADORES = 2;
    private final static Random RND = new Random();
    private int numGanador;
    private boolean iniciado = false;

    AdivinaNum() {
        this.numGanador = RND.nextInt(NUM_MAX) + 1;
    }

    AdivinaNum(int numGanador) {
        this.numGanador = numGanador;
    }

    /**
     * Valora el número respecto al número ganador
     * 
     * @param num Número a valorar
     * @return
     *         - {@code true} si {@code numGanador} < {@code num}
     *         <p>
     *         - {@code false} si {@code numGanador} > {@code num}
     *         <p>
     *         - {@code null} si {@code numGanador} = {@code num}
     */
    public Boolean valorarNum(int num) {
        iniciado = true;
        if (numGanador < num) {
            return true;
        } else if (numGanador > num) {
            return false;
        } else {
            return null;
        }
    }

    /**
     * Genera un número random entre 0 y {@code NUM_MAX} (incluido) y los asigna a
     * numGanador
     * 
     * @return Número generado
     */
    public int regenerarNumGanador() {
        iniciado = false;
        numGanador = RND.nextInt(NUM_MAX + 1);
        return numGanador;
    }

    public static int getNumMax() {
        return NUM_MAX;
    }

    public static int getMinJugadores() {
        return MIN_JUGADORES;
    }

    public int getNumGanador() {
        return numGanador;
    }

    public void setNumGanador(int numGanador) {
        iniciado = false;
        this.numGanador = numGanador;
    }

    public boolean isIniciado() {
        return iniciado;
    }
}
