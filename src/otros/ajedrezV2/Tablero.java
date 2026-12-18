package otros.ajedrezV2;

import java.util.Iterator;
import java.util.Set;
import java.util.TreeSet;

import otros.ajedrezV2.Utilidades.PiezaException;
import otros.ajedrezV2.piezas.Alfil;
import otros.ajedrezV2.piezas.Caballo;
import otros.ajedrezV2.piezas.Peon;
import otros.ajedrezV2.piezas.Pieza;
import otros.ajedrezV2.piezas.Reina;
import otros.ajedrezV2.piezas.Rey;
import otros.ajedrezV2.piezas.Torre;


public class Tablero {
    private final static int TAMAÑO_LADO_TABLERO = 8;
    private final static String CASILLA_VACIA = "-";
    private Pieza[][] tabPiezas = new Pieza[TAMAÑO_LADO_TABLERO][TAMAÑO_LADO_TABLERO];

    public Tablero() {
    }

    public Tablero(Set<Pieza> piezas){
        if (piezas.contains(piezas)) {
            
        }
        for (Pieza p : piezas) {
            this.tabPiezas[p.getPosY()][p.getPosX()] = p;
        }
    }

    public Tablero(Pieza[][] tablero){
        this.tabPiezas = tablero;
        boolean hasWhiteKing = false;
        boolean hasBlackKing = false;
        boolean hasOneEach = true;
        for (int y = 0; y < tablero.length && hasOneEach; y++) {
            for (int x = 0; x < tablero[y].length && hasOneEach; x++) {
                Pieza p = tablero[y][x];
                if ( p != null) {
                    if (p.getPosX() != x || p.getPosY() != y) {
                        throw new PiezaException("Los valores de la posición de las pieza en x:" + x + ", y:" + y + " no están bien asignados");
                    }
                    if (p instanceof Rey) {
                        if (p.isWhite()) {
                            if (!hasWhiteKing) {
                                hasWhiteKing = true;
                            } else {
                                hasOneEach = false;
                            }
                        } else {
                            if (!hasBlackKing) {
                                hasBlackKing = true;
                            } else {
                                hasOneEach = false;
                            }
                        }
                    }
                }
            }
        }
        hasOneEach = (hasBlackKing && hasWhiteKing && hasOneEach);
        if (!hasOneEach) {
            throw new PiezaException("En un tablero debe haber exactamente un rey de cada color");
        }
    }

    public synchronized boolean isCheckMate(boolean toWhite) {
        boolean isCheck = isCheck(toWhite);
        if (isCheck) {
            //TODO compobar si es Jacke Mate
        }
        return isCheck;
    }
    public synchronized boolean isCheck(boolean toWhite){
        Pieza[] p = getPiezasActivas();
        Pieza reyAtacked = null;
        int posDifColores = -1;
        for (int i = 0; i < p.length; i++) {
            if (p[i] instanceof Rey) {
                if (toWhite) {
                    if (p[i].isWhite()) {
                        reyAtacked = p[i];
                    }
                } else {
                    if (!p[i].isWhite()) {
                        reyAtacked = p[i];
                    }
                }
            }
            if (p[i].isWhite()) {
                posDifColores = (toWhite ? i : p.length - i);
            }
        }
        boolean isCheck = false;
        if (toWhite) {
            for (int i = 0; i < posDifColores && !isCheck; i++) { // Solo las piezas negras
                validarMovimiento(p[i].getPosicion(), reyAtacked.getPosicion(), !reyAtacked.isWhite());
            }
        } else {
            for (int i = posDifColores; i < p.length && !isCheck; i++) { // Solo las piezas blancas
                validarMovimiento(p[i].getPosicion(), reyAtacked.getPosicion(), !reyAtacked.isWhite());
            }
        }
        return isCheck;
    }

    public static String[][] getTableroVacio() {
        String[][] tabVacio = new String[TAMAÑO_LADO_TABLERO][TAMAÑO_LADO_TABLERO];
        for (int i = 0; i < tabVacio.length; i++) {
            for (int j = 0; j < tabVacio[i].length; j++) {
                tabVacio[i][j] = CASILLA_VACIA;
            }
        }
        return tabVacio;
    }

    public static Set<Pieza> getPiezasBase(){
        Set<Pieza> lPiezas = new TreeSet<>();
        int[] posicionesX = new int[2];
        int[] posicionesY = new int[]{0, 7};
        final int POS_B = 0;
        final int POS_W = 1;

        //Peones
        for (int i = 0; i < 8; i++) {
            lPiezas.add(new Peon(false, i, 1));
            lPiezas.add(new Peon(true, i, 6));
        }

        //Reyes y Reinas
        posicionesX[0] = 4;
        posicionesX[1] = 3;

        //Reis
        lPiezas.add(new Rey(false, posicionesX[0], posicionesY[POS_B]));
        lPiezas.add(new Rey(true, posicionesX[0], posicionesY[POS_W]));

        //Reinas
        lPiezas.add(new Reina(false, posicionesX[1], posicionesY[POS_B]));
        lPiezas.add(new Reina(true, posicionesX[1], posicionesY[POS_W]));

        //Alfiles
        posicionesX[0] = 2;
        posicionesX[1] = 5;
        for (int i = 0; i < posicionesX.length; i++) {
            lPiezas.add(new Alfil(false, posicionesX[i], posicionesY[POS_B]));
            lPiezas.add(new Alfil(true, posicionesX[i], posicionesY[POS_W]));
        }

        //Caballos
        posicionesX[0] = 1;
        posicionesX[1] = 6;
        for (int i = 0; i < posicionesX.length; i++) {
            lPiezas.add(new Caballo(false, posicionesX[i], posicionesY[POS_B]));
            lPiezas.add(new Caballo(true, posicionesX[i], posicionesY[POS_W]));
        }

        //Torres
        posicionesX[0] = 0;
        posicionesX[1] = 7;
        for (int i = 0; i < posicionesX.length; i++) {
            lPiezas.add(new Torre(false, posicionesX[i], posicionesY[POS_B]));
            lPiezas.add(new Torre(true, posicionesX[i], posicionesY[POS_W]));
        }

        return lPiezas;
    }

    public synchronized Pieza[] getPiezasActivas() {
        Set<Pieza> lPiezas = new TreeSet<>();
        for (int i = 0; i < this.tabPiezas.length; i++) {
            for (Pieza pieza : this.tabPiezas[i]) {
                if (pieza != null) {
                    lPiezas.add(pieza);
                }
            }
        }
        Pieza[] p = new Pieza[lPiezas.size()];
        Iterator<Pieza> it = lPiezas.iterator();
        for (int i = 0; it.hasNext(); i++) {
            p[i] = it.next();
        }
        return p;
    }
    public synchronized String getTableroString() {
        String res = "";
        Pieza[] piezasActivas = getPiezasActivas();
        String[][] tablero = Tablero.getTableroVacio();
        for (Pieza pieza : piezasActivas) {
            Integer[] posiciones = pieza.getPosicion();
            tablero[posiciones[Pieza.POS_Y]][posiciones[Pieza.POS_X]] = pieza.getForma();
        }

        for (int i = 0; i < tablero.length; i++) {
            for (int j = 0; j < tablero[i].length; j++) {
                if (j == tablero[i].length - 1) {
                    res += tablero[i][j];
                } else {
                    res += tablero[i][j] + " ";
                }
            }
            if (i != tablero.length - 1) {
                res += "\n";
            }
        }
        return res;
    }
    public synchronized Pieza getPieza(int x, int y){
        return this.tabPiezas[y][x];
    }

    public synchronized boolean validarMovimiento(Integer[] posPieza, Integer[] posXY, boolean isWhiteTurn){ //TODO comprobar si funciona
        if (posXY == null || posPieza == null) {
            return false;
        }
        Pieza p = getPieza(posPieza[Pieza.POS_X], posPieza[Pieza.POS_Y]);
        if (p == null || (p.isWhite() != isWhiteTurn)) {
            return false;
        }
        boolean isValido = true;
        boolean isEating = getPieza(posXY[Pieza.POS_X], posXY[Pieza.POS_Y]) != null;
        if (p.validarMov(posXY, isEating)) {
            if (!(p.getForma().equalsIgnoreCase("C"))) {
                for (int i = p.getPosicion()[Pieza.POS_X]; i < posXY[Pieza.POS_X]; i++) {
                    for (int j = p.getPosicion()[Pieza.POS_Y]; j < posXY[Pieza.POS_Y]; j++) {
                        if (getPieza(i, j) != null){
                            if ((p.getForma().equalsIgnoreCase("R"))) {
                                Pieza[] piezas = getPiezasActivas();
                                for (int k = 0; k < piezas.length && isValido; k++) {
                                    Pieza pieza = piezas[k];
                                    if (pieza.isWhite() != p.isWhite() && !pieza.getClass().equals(p.getClass())) {
                                        if (validarMovimiento(pieza.getPosicion(), p.getPosicion(), pieza.isWhite())) {
                                            isValido = false;
                                        }
                                    }
                                }
                            } else {
                                isValido = false;
                            }
                        }
                    }
                }
            }
        } else {
            isValido = false;
        }
        return isValido;
    }
}
