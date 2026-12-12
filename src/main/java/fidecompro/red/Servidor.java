package fidecompro.red;

import fidecompro.servicio.RepositorioDatos;
import fidecompro.servicio.ServicioInventario;
import fidecompro.servicio.ValidacionException;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocket;

/**
 * Servidor principal del sistema Fidecompro.
 *
 * Recibe las solicitudes de los clientes y administra
 * las conexiones mediante un conjunto de hilos.
 * La comunicación se realiza utilizando TLS.
 *
 * @author Kenneth
 */
public final class Servidor {

    public static void main(String[] args)
            throws IOException, ClassNotFoundException {

        // Puerto utilizado para la comunicación.
        int puerto = Integer.getInteger(
                "fidecompro.puerto", 5050);

        // Define la ubicación de la base de datos H2.
        Path archivo = Path.of(
                System.getProperty(
                        "fidecompro.datos",
                        "datos/fidecompro"));

        // Inicializa el repositorio y el servicio de inventario.
        ServicioInventario servicio =
                new ServicioInventario(
                        new RepositorioDatos(archivo));

        // Administra las conexiones de varios clientes.
        ThreadPoolExecutor hilos =
                new ThreadPoolExecutor(
                        4,
                        8,
                        30,
                        TimeUnit.SECONDS,
                        new ArrayBlockingQueue<>(64));

        // Crea el servidor utilizando una conexión cifrada.
        try (SSLServerSocket servidor =
                (SSLServerSocket) SSLServerSocketFactory
                        .getDefault()
                        .createServerSocket(
                                puerto,
                                50,
                                InetAddress.getLoopbackAddress())) {

            System.out.println(
                    "Servidor Fidecompro iniciado correctamente.");

            System.out.println(
                    "Servidor disponible en localhost:" + puerto);

            System.out.println(
                    "Base de datos H2: "
                    + archivo.toAbsolutePath()
                    + ".mv.db");

            System.out.println(
                    "Esperando conexiones de clientes...");

            // Mantiene el servidor disponible para
            // recibir nuevas solicitudes.
            while (!servidor.isClosed()) {

                SSLSocket cliente =
                        (SSLSocket) servidor.accept();

                try {

                    // Asigna la solicitud a un hilo disponible.
                    hilos.execute(
                            () -> atender(cliente, servicio));

                } catch (RejectedExecutionException ex) {

                    System.err.println(
                            "Se alcanzó el límite de conexiones.");

                    cliente.close();
                }
            }

        } finally {

            // Finaliza los hilos al detener el servidor.
            hilos.shutdownNow();
        }
    }

    /**
     * Procesa las solicitudes enviadas por los clientes.
     */
    private static void atender(
            SSLSocket cliente,
            ServicioInventario servicio) {

        try (cliente) {

            // Establece un tiempo máximo de espera.
            cliente.setSoTimeout(15_000);

            // Recibe los datos enviados por el cliente.
            DataInputStream entrada =
                    new DataInputStream(
                            cliente.getInputStream());

            // Permite enviar la respuesta al cliente.
            DataOutputStream salida =
                    new DataOutputStream(
                            cliente.getOutputStream());

            // Obtiene la operación y el identificador de sesión.
            String comando = entrada.readUTF();
            String token = entrada.readUTF();

            List<String> campos =
                    Protocolo.leerLista(entrada);

            // Muestra la operación recibida en la consola.
            System.out.println(
                    "Solicitud recibida: " + comando);

            List<List<String>> filas;

            try {

                // Procesa la operación solicitada.
                filas = servicio.ejecutar(
                        comando, token, campos);

            } catch (ValidacionException ex) {

                enviarError(salida, ex.getMessage());

                return;

            } catch (IOException ex) {

                System.err.println(
                        "Error de base de datos: "
                        + ex.getMessage());

                enviarError(
                        salida,
                        "No fue posible completar la operación.");

                return;
            }

            // Informa que la operación se realizó correctamente.
            salida.writeBoolean(true);
            salida.writeUTF("");
            salida.writeInt(filas.size());

            // Envía los registros correspondientes.
            for (List<String> fila : filas) {

                Protocolo.escribirLista(salida, fila);
            }

            salida.flush();

        } catch (IOException ex) {

            System.err.println(
                    "Conexión finalizada: "
                    + ex.getMessage());
        }
    }

    /**
     * Comunica al cliente los errores encontrados
     * durante el procesamiento de una solicitud.
     */
    private static void enviarError(
            DataOutputStream salida,
            String mensaje) throws IOException {

        salida.writeBoolean(false);
        salida.writeUTF(mensaje);
        salida.flush();
    }
}