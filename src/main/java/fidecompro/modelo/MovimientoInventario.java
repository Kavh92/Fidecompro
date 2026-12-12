package fidecompro.modelo;

import java.time.LocalDateTime;

/**
 * Registra los movimientos realizados en el inventario.
 * Permite identificar las entradas y salidas de productos,
 * así como el usuario responsable de cada operación.
 *
 * @author Kenneth
 */
public final class MovimientoInventario extends Entidad {

    private static final long serialVersionUID = 1L;

    public final int productoId;
    public final int cantidad;
    public final String usuario;
    public final String motivo;
    public final LocalDateTime fecha;

    /**
     * Registra un nuevo movimiento utilizando
     * la fecha y hora actual del sistema.
     */
    public MovimientoInventario(
            int id,
            int productoId,
            int cantidad,
            String usuario,
            String motivo) {

        this(id, productoId, cantidad,
                usuario, motivo, LocalDateTime.now());
    }

    /**
     * Permite recuperar los movimientos almacenados
     * en la base de datos, conservando la fecha
     * original en la que se realizó cada operación.
     */
    public MovimientoInventario(
            int id,
            int productoId,
            int cantidad,
            String usuario,
            String motivo,
            LocalDateTime fecha) {

        super(id);

        this.productoId = productoId;
        this.cantidad = cantidad;
        this.usuario = usuario;
        this.motivo = motivo;
        this.fecha = fecha;
    }

    /**
     * Genera una descripción del movimiento según
     * corresponda a una entrada o salida de productos.
     */
    @Override
    public String descripcion() {

        if (cantidad < 0) {

            return "Salida de "
                    + Math.abs(cantidad)
                    + " unidades: "
                    + motivo;

        } else {

            return "Entrada de "
                    + cantidad
                    + " unidades: "
                    + motivo;
        }
    }
}