package otros.ajedrezV2.piezas;

import otros.ajedrez.Utilidades.PiezaException;

public class Peon extends Pieza {

    public Peon(boolean isWhite, int x, int y) {
        super(isWhite, x, y);
    }

    @Override
    public boolean validarMov(Integer[] pos, Boolean isEating) {
        if (pos == null) {
            return true;
        }
        if (!validarNewPos(pos) || pos.length != posicion.length) {
            return false;
        }
        boolean valido = false;
        boolean isAvanzar = isWhite ? (pos[POS_Y] == posicion[POS_Y] + 1) : (pos[POS_Y] == posicion[POS_Y] - 1);
        boolean isDiagonal = Math.abs(pos[POS_X] - posicion[POS_X]) == 1;
        boolean isMismaCol = pos[POS_X] == posicion[POS_X];
        if (isAvanzar) {
            if (isEating == null) {
                if (isMismaCol || isDiagonal) {
                    valido = true;
                }
            } else {
                if (isEating && isDiagonal) {
                    valido = true;
                } else if (!isEating && isMismaCol){
                    valido = true;
                }
            }
        }
        return valido;
    }
    @Override
    protected char getIdentificador() {
        return 'P';
    }
    @Override
    public int[] getPosXIni() {
        int[] posicionesX = new int[8];
        for (int i = 0; i < posicionesX.length; i++) {
            posicionesX[i] = i;
        }
        return posicionesX;
    }
    @Override
    public int getPosYIni() {
        return isWhite  ? TAMAÑO_TABLERO - 2 : 1;
    }
}
