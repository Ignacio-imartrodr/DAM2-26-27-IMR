package otros.ajedrezV2.piezas;

import otros.ajedrez.Utilidades.PiezaException;

public class Rey extends Pieza {

    public Rey(boolean isWhite, int x, int y) {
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
        boolean isTranversal = (Math.abs(pos[POS_X] - posicion[POS_X]) == 1 && pos[POS_Y] == posicion[POS_Y])
                            || (Math.abs(pos[POS_Y] - posicion[POS_Y]) == 1 && pos[POS_X] == posicion[POS_X]);
        boolean isDiagonal = Math.abs(pos[POS_X] - posicion[POS_X]) == 1 && Math.abs(pos[POS_Y] - posicion[POS_Y]) == 1;
        if (isTranversal || isDiagonal) {
            valido = true;
        }
        return valido;
    }
    @Override
    protected char getIdentificador() {
        return 'R';
    }
    @Override
    public int[] getPosXIni() {
        return new int[] {4};
    }
}
