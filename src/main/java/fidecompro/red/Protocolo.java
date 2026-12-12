package fidecompro.red;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Define la forma en que se intercambia información
 * entre el cliente y el servidor de Fidecompro.
 *
 * Permite enviar y recibir los datos necesarios
 * para realizar las operaciones del sistema.
 *
 * @author Kenneth
 */
public final class Protocolo {

    // Permite enviar una factura con un máximo
    // de 100 productos diferentes.
    private static final int MAX_CAMPOS = 301;

    /**
     * Evita la creación de instancias, debido a que
     * los métodos de esta clase son estáticos.
     */
    private Protocolo() {
    }

    /**
     * Envía una lista de datos mediante el flujo
     * de salida de la conexión.
     */
    public static void escribirLista(
            DataOutputStream salida,
            List<String> campos) throws IOException {

        // Comprueba que la cantidad de campos
        // se encuentre dentro del límite permitido.
        if (campos.size() > MAX_CAMPOS) {

            throw new IOException(
                    "Se superó la cantidad de campos permitida.");
        }

        // Envía la cantidad de elementos de la lista.
        salida.writeInt(campos.size());

        // Envía cada uno de los valores.
        for (String campo : campos) {

            salida.writeUTF(campo);
        }
    }

    /**
     * Recibe los datos enviados mediante la conexión
     * y los almacena en una lista.
     */
    public static List<String> leerLista(
            DataInputStream entrada) throws IOException {

        // Obtiene la cantidad de elementos recibidos.
        int cantidad = entrada.readInt();

        // Valida la cantidad antes de procesar los datos.
        if (cantidad < 0 || cantidad > MAX_CAMPOS) {

            throw new IOException(
                    "Cantidad de campos inválida.");
        }

        List<String> campos =
                new ArrayList<>(cantidad);

        // Recupera cada elemento recibido.
        for (int i = 0; i < cantidad; i++) {

            campos.add(entrada.readUTF());
        }

        return campos;
    }
}