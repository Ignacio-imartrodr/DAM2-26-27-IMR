package otros.ajedrezV2.piezas;

import java.util.Arrays;

public abstract class Pieza implements Comparable<Pieza>{
    //TODO validar que no se salten entre si (quizas implementar en tablero)
    protected int[] posicion; //Guarda fila(x) - columna(y), ten cuidado al ponerlo en un doble array[y][x]
    protected boolean isWhite;
    public final static int POS_X = 0;
    public final static int POS_Y = 1;

    Pieza(boolean isWhite, int x, int y){
        this.isWhite = isWhite;
        posicion = new int[] {x, y};
    }

    public Integer getPosX(){
        if (inTablero()) {
            return posicion[POS_X];
        }
        return null;
    }

    public Integer getPosY(){
        if (inTablero()) {
            return posicion[POS_X];
        }
        return null;
    }
    
    public boolean inTablero() {
        return posicion != null;
    }

    public String getForma(){
        return isWhite ? String.valueOf(getIdentificador()).toUpperCase() : String.valueOf(getIdentificador()).toLowerCase();
    }

    protected abstract char getIdentificador();

    public boolean isWhite() {
        return isWhite;
    }

    public boolean setPosicion(int x, int y) {
        boolean correcto = validarNewPos(x, y);
        
        if (correcto) {
            this.posicion[POS_X] = x;
            this.posicion[POS_Y] = y;
        }

        return correcto;
    }

    public abstract boolean validarNewPos(int x, int y);
    public abstract int cantidadInicial();
    
    @Override
    public int compareTo(Pieza o) {
        int compColor = Boolean.compare(!o.isWhite(), !this.isWhite());// Primero el color blanco y luego el negro
        if (compColor != 0) {
            return compColor;
        }

        int compLetra = Character.compare(this.getIdentificador(), o.getIdentificador());// Ordena por Tipo de pieza
        if (compLetra != 0) {
            return compLetra;
        }

        int compPosY = Integer.compare(o.getPosY(), this.getPosY());// De arriva a abajo en el tablero
        if (compPosY != 0) {
            return compPosY;
        }

        //compPosX
        return Integer.compare(o.getPosX(), this.getPosX());// De izquierda a derecha en el tablero
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + Arrays.hashCode(posicion);
        result = prime * result + (isWhite ? 1237 : 1231);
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
        Pieza other = (Pieza) obj;
        if (isWhite != other.isWhite)
            return false;
        if (!Arrays.equals(posicion, other.posicion))
            return false;
        return true;
    }
}
