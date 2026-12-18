package otros.ajedrezV2.piezas;

import otros.ajedrez.Utilidades.PiezaException;

public class Alfil extends Pieza {

    public Alfil(boolean isWhite, int x, int y) {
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
        boolean isDiagonal = Math.abs(pos[POS_X] - posicion[POS_X]) == Math.abs(pos[POS_Y] - posicion[POS_Y]);
        if (isDiagonal) {
            valido = true;
        }
        return valido;
    }
    @Override
    protected char getIdentificador() {
        return 'A';
    }
    @Override
    public int[] getPosXIni() {
        return new int[] {2, 5};
    }
}
