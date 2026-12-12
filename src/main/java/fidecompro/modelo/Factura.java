package fidecompro.modelo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Representa una factura generada por el sistema Fidecompro.
 * Contiene la información del cliente, el usuario responsable
 * y los productos incluidos en la venta.
 *
 * @author Kenneth
 */
public record Factura(
        String numero,
        Cliente cliente,
        String usuario,
        List<Linea> lineas) {

    /**
     * Representa el detalle de cada producto
     * agregado a la factura.
     */
    public record Linea(
            Producto producto,
            int cantidad) {

        /**
         * Calcula el importe correspondiente al producto,
         * tomando en cuenta su precio y la cantidad vendida.
         */
        public BigDecimal importe() {

            return producto.precio.multiply(
                    BigDecimal.valueOf(cantidad));
        }
    }

    /**
     * Calcula el monto total de la factura mediante
     * la suma de los importes de cada producto.
     */
    public BigDecimal total() {

        BigDecimal total = BigDecimal.ZERO;

        for (Linea linea : lineas) {

            total = total.add(linea.importe());
        }

        return total;
    }
}