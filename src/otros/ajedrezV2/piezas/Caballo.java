package otros.ajedrezV2.piezas;

import otros.ajedrez.Utilidades.PiezaException;

public class Caballo extends Pieza {
    
    public Caballo(boolean isWhite, int x, int y) {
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
        boolean isLShape = (Math.abs(pos[POS_X] - posicion[POS_X]) == 2 && Math.abs(pos[POS_Y] - posicion[POS_Y]) == 1)
                            || (Math.abs(pos[POS_Y] - posicion[POS_Y]) == 2 && Math.abs(pos[POS_X] - posicion[POS_X]) == 1);
        if (isLShape) {
            valido = true;
        }
        return valido;
    }
    @Override
    protected char getIdentificador() {
        return 'C';
    }
    @Override
    public int[] getPosXIni() {
        return new int[] {1, 6};
    }
}
