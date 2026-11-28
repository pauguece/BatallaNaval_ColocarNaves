package model.entity;

import enums.EstadoNave;
import enums.Orientacion;
import enums.TipoNave;
import java.util.ArrayList;
import java.util.List;
import model.valueObject.Casilla;

/**
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class Nave {

    private final int id;
    private TipoNave tipo;
    private int impactos;
    private Orientacion orientacion;
    private boolean colocada;
    private final List<Casilla> casillasOcupadas;

    public Nave(int id, TipoNave tipo, Orientacion orientacion) {
        this.id = id;
        this.tipo = tipo;
        this.orientacion = orientacion;
        this.impactos = 0;
        this.colocada = false;
        this.casillasOcupadas = new ArrayList<>();
    }

    /**
     * Constructor sin id (se conserva por compatibilidad).
     */
    public Nave(TipoNave tipo, Orientacion orientacion) {
        this(-1, tipo, orientacion);
    }

    /**
     * cu_colocarNaves_FB 7: solo se puede rotar mientras la nave no está en el
     * tablero.
     */
    public void setOrientacion(Orientacion orientacion) {
        if (!colocada) {
            this.orientacion = orientacion;
        }
    }

    /**
     * cu_reubicarNave_FA 15: la nave deja de ocupar casillas.
     */
    public void limpiarCasillas() {
        this.casillasOcupadas.clear();
    }

    public boolean recibirDisparo() {
        this.impactos++;
        return estaHundida();
    }

    public boolean estaHundida() {
        return impactos >= tipo.getTamano();
    }

    public EstadoNave getEstado() {
        if (estaHundida()) {
            return EstadoNave.HUNDIDA;
        }
        return impactos > 0 ? EstadoNave.DAÑADA : EstadoNave.SIN_DAÑOS;
    }

    public void agregarCasilla(Casilla casilla) {
        this.casillasOcupadas.add(casilla);
    }

    public boolean ocupaCasilla(Casilla casilla) {
        return casillasOcupadas.contains(casilla);
    }

    public int getId() {
        return id;
    }

    public TipoNave getTipo() {
        return tipo;
    }

    public Orientacion getOrientacion() {
        return orientacion;
    }

    public boolean isColocada() {
        return colocada;
    }

    public void setColocada(boolean colocada) {
        this.colocada = colocada;
    }

    public List<Casilla> getCasillasOcupadas() {
        return casillasOcupadas;
    }

    /**
     * Alias usado en cu_reubicarNave_FA (getCasillas).
     */
    public List<Casilla> getCasillas() {
        return getCasillasOcupadas();
    }
}
