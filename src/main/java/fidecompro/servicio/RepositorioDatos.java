package fidecompro.servicio;

import fidecompro.modelo.Categoria;
import fidecompro.modelo.Cliente;
import fidecompro.modelo.Factura;
import fidecompro.modelo.MovimientoInventario;
import fidecompro.modelo.Producto;
import fidecompro.modelo.Usuario;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Administra la conexión con la base de datos de Fidecompro.
 *
 * Esta clase permite almacenar y recuperar la información
 * relacionada con los usuarios, clientes, productos,
 * categorías, facturas y movimientos de inventario.
 *
 * Se utiliza JDBC para realizar las operaciones sobre
 * la base de datos H2.
 *
 * @author Kenneth
 */
public class RepositorioDatos {

    // Conexión utilizada para acceder a la base de datos.
    private final Connection db;

    // Conserva el estado anterior para identificar los cambios.
    private Estado anterior = new Estado();

    /**
     * Establece la conexión con la base de datos.
     * Cuando el sistema se ejecuta por primera vez,
     * se crean las tablas necesarias.
     */
    public RepositorioDatos(Path archivo) throws IOException {

        try {

            db = DriverManager.getConnection(
                    "jdbc:h2:file:" + archivo.toAbsolutePath(),
                    "sa",
                    "");

            // Permite controlar las transacciones manualmente.
            db.setAutoCommit(false);

            crearTablas();

        } catch (SQLException ex) {

            throw new IOException(
                    "No fue posible conectar con la base de datos.",
                    ex);
        }
    }

    /**
     * Crea las tablas necesarias para el funcionamiento
     * del sistema cuando todavía no existen.
     */
    private void crearTablas() throws SQLException {

        try (Statement sentencia = db.createStatement()) {

            // Almacena las credenciales de los usuarios.
            sentencia.execute("""
                CREATE TABLE IF NOT EXISTS usuarios (
                    id INT PRIMARY KEY,
                    nombre VARCHAR UNIQUE,
                    huella VARCHAR,
                    sal VARCHAR
                )
            """);

            // Almacena la información de los clientes.
            sentencia.execute("""
                CREATE TABLE IF NOT EXISTS clientes (
                    id INT PRIMARY KEY,
                    identificacion VARCHAR UNIQUE,
                    nombre VARCHAR,
                    telefono VARCHAR,
                    correo VARCHAR,
                    direccion VARCHAR,
                    activo BOOLEAN
                )
            """);

            // Permite clasificar los productos.
            sentencia.execute("""
                CREATE TABLE IF NOT EXISTS categorias (
                    id INT PRIMARY KEY,
                    nombre VARCHAR UNIQUE,
                    detalle VARCHAR
                )
            """);

            // Registra los productos y sus existencias.
            sentencia.execute("""
                CREATE TABLE IF NOT EXISTS productos (
                    id INT PRIMARY KEY,
                    codigo VARCHAR UNIQUE,
                    nombre VARCHAR,
                    categoria INT REFERENCES categorias(id),
                    precio DECIMAL(12,2),
                    saldo INT CHECK(saldo >= 0)
                )
            """);

            // Almacena la información general de cada factura.
            sentencia.execute("""
                CREATE TABLE IF NOT EXISTS facturas (
                    numero VARCHAR PRIMARY KEY,
                    fecha TIMESTAMP,
                    cliente INT REFERENCES clientes(id),
                    comprador VARCHAR,
                    usuario VARCHAR REFERENCES usuarios(nombre),
                    total DECIMAL(30,2)
                )
            """);

            // Registra los productos incluidos en cada factura.
            sentencia.execute("""
                CREATE TABLE IF NOT EXISTS detalles (
                    numero VARCHAR REFERENCES facturas(numero),
                    producto INT REFERENCES productos(id),
                    descripcion VARCHAR,
                    cantidad INT CHECK(cantidad > 0),
                    precio DECIMAL(12,2),
                    PRIMARY KEY(numero, producto)
                )
            """);

            // Conserva el historial de entradas y salidas.
            sentencia.execute("""
                CREATE TABLE IF NOT EXISTS movimientos (
                    id INT PRIMARY KEY,
                    producto INT REFERENCES productos(id),
                    cantidad INT,
                    usuario VARCHAR REFERENCES usuarios(nombre),
                    motivo VARCHAR,
                    fecha TIMESTAMP,
                    factura VARCHAR REFERENCES facturas(numero)
                )
            """);

            db.commit();
        }
    }

    /**
     * Recupera la información almacenada en la base de datos
     * cuando se inicia el servidor.
     */
    public Estado cargar() throws IOException {

        Estado estado = new Estado();

        try (Statement sentencia = db.createStatement()) {

            // Recupera los usuarios registrados.
            ResultSet resultado = sentencia.executeQuery(
                    "SELECT * FROM usuarios");

            while (resultado.next()) {

                Usuario usuario = new Usuario(
                        resultado.getInt("id"),
                        resultado.getString("nombre"),
                        resultado.getString("huella"),
                        resultado.getString("sal"));

                estado.usuarios.put(
                        usuario.nombre,
                        usuario);
            }

            // Recupera los clientes registrados.
            resultado = sentencia.executeQuery(
                    "SELECT * FROM clientes ORDER BY id");

            while (resultado.next()) {

                Cliente cliente = new Cliente(
                        resultado.getInt("id"),
                        resultado.getString("identificacion"),
                        resultado.getString("nombre"),
                        resultado.getString("telefono"),
                        resultado.getString("correo"),
                        resultado.getString("direccion"),
                        resultado.getBoolean("activo"));

                estado.clientes.put(
                        cliente.id,
                        cliente);
            }

            // Recupera las categorías.
            resultado = sentencia.executeQuery(
                    "SELECT * FROM categorias ORDER BY id");

            while (resultado.next()) {

                Categoria categoria = new Categoria(
                        resultado.getInt("id"),
                        resultado.getString("nombre"),
                        resultado.getString("detalle"));

                estado.categorias.put(
                        categoria.id,
                        categoria);
            }

            // Recupera los productos y sus existencias.
            resultado = sentencia.executeQuery(
                    "SELECT * FROM productos ORDER BY id");

            while (resultado.next()) {

                Categoria categoria = estado.categorias.get(
                        resultado.getInt("categoria"));

                Producto producto = new Producto(
                        resultado.getInt("id"),
                        resultado.getString("codigo"),
                        resultado.getString("nombre"),
                        categoria,
                        resultado.getBigDecimal("precio"),
                        resultado.getInt("saldo"));

                estado.productos.put(
                        producto.id,
                        producto);
            }

            // Recupera el historial de movimientos.
            resultado = sentencia.executeQuery(
                    "SELECT * FROM movimientos ORDER BY id");

            while (resultado.next()) {

                MovimientoInventario movimiento =
                        new MovimientoInventario(
                                resultado.getInt("id"),
                                resultado.getInt("producto"),
                                resultado.getInt("cantidad"),
                                resultado.getString("usuario"),
                                resultado.getString("motivo"),
                                resultado.getTimestamp("fecha")
                                        .toLocalDateTime());

                estado.movimientos.add(movimiento);
            }

            // Obtiene el siguiente identificador disponible
            // para evitar registros duplicados al reiniciar.
            for (String tabla : List.of(
                    "usuarios",
                    "clientes",
                    "categorias",
                    "productos",
                    "movimientos")) {

                resultado = sentencia.executeQuery(
                        "SELECT MAX(id) FROM " + tabla);

                if (resultado.next()) {

                    estado.siguiente = Math.max(
                            estado.siguiente,
                            resultado.getInt(1) + 1);
                }
            }

            // Finaliza la lectura de los registros.
            db.commit();

            // Conserva una copia del estado recuperado.
            anterior = estado.copia();

            return estado;

        } catch (SQLException ex) {

            throw new IOException(
                    "Ocurrió un error al recuperar los datos.",
                    ex);
        }
    }

    /**
     * Ejecuta instrucciones SQL utilizando parámetros.
     * Esto permite separar los valores ingresados por
     * el usuario de las instrucciones de la base de datos.
     */
    private void escribir(
            String sql,
            Object... valores) throws SQLException {

        try (PreparedStatement sentencia =
                db.prepareStatement(sql)) {

            // Asigna los valores correspondientes.
            for (int i = 0; i < valores.length; i++) {

                sentencia.setObject(
                        i + 1,
                        valores[i]);
            }

            sentencia.executeUpdate();
        }
    }

    /**
     * Guarda los cambios realizados en el sistema
     * cuando la operación no corresponde a una venta.
     */
    public void guardar(Estado estado) throws IOException {

        guardar(estado, null);
    }

    /**
     * Almacena los cambios realizados en el inventario.
     *
     * Cuando se realiza una venta, la factura, sus detalles
     * y los movimientos se guardan dentro de una misma
     * transacción para mantener la integridad de los datos.
     */
    public void guardar(
            Estado estado,
            Factura factura) throws IOException {

        try {

            db.setAutoCommit(false);

            // Registra los usuarios nuevos.
            for (Usuario usuario : estado.usuarios.values()) {

                if (!anterior.usuarios.containsKey(
                        usuario.nombre)) {

                    escribir(
                            "INSERT INTO usuarios "
                            + "(id, nombre, huella, sal) "
                            + "VALUES (?, ?, ?, ?)",
                            usuario.id,
                            usuario.nombre,
                            usuario.hash,
                            usuario.sal);
                }
            }

            // Guarda los clientes nuevos o modificados.
            for (Cliente cliente : estado.clientes.values()) {

                if (anterior.clientes.get(cliente.id)
                        != cliente) {

                    escribir(
                            "MERGE INTO clientes "
                            + "(id, identificacion, nombre, "
                            + "telefono, correo, direccion, activo) "
                            + "KEY(id) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                            cliente.id,
                            cliente.identificacion,
                            cliente.nombre,
                            cliente.telefono,
                            cliente.correo,
                            cliente.direccion,
                            cliente.activo);
                }
            }

            // Registra las categorías nuevas.
            for (Categoria categoria
                    : estado.categorias.values()) {

                if (!anterior.categorias.containsKey(
                        categoria.id)) {

                    escribir(
                            "INSERT INTO categorias "
                            + "(id, nombre, detalle) "
                            + "VALUES (?, ?, ?)",
                            categoria.id,
                            categoria.nombre,
                            categoria.detalle);
                }
            }

            // Guarda los productos y actualiza sus existencias.
            for (Producto producto
                    : estado.productos.values()) {

                if (anterior.productos.get(producto.id)
                        != producto) {

                    escribir(
                            "MERGE INTO productos "
                            + "(id, codigo, nombre, categoria, "
                            + "precio, saldo) "
                            + "KEY(id) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                            producto.id,
                            producto.codigo,
                            producto.nombre,
                            producto.categoria.id,
                            producto.precio,
                            producto.existencias);
                }
            }

            // Comprueba si la operación corresponde
            // a la confirmación de una factura.
            if (factura != null) {

                // Registra la información general de la venta.
                escribir(
                        "INSERT INTO facturas "
                        + "(numero, fecha, cliente, comprador, "
                        + "usuario, total) "
                        + "VALUES (?, CURRENT_TIMESTAMP, "
                        + "?, ?, ?, ?)",
                        factura.numero(),
                        factura.cliente().id,
                        factura.cliente().descripcion(),
                        factura.usuario(),
                        factura.total());

                // Registra los productos de la factura.
                for (Factura.Linea linea
                        : factura.lineas()) {

                    escribir(
                            "INSERT INTO detalles "
                            + "(numero, producto, descripcion, "
                            + "cantidad, precio) "
                            + "VALUES (?, ?, ?, ?, ?)",
                            factura.numero(),
                            linea.producto().id,
                            linea.producto().descripcion(),
                            linea.cantidad(),
                            linea.producto().precio);
                }
            }

            // Registra únicamente los movimientos nuevos.
            for (int i = anterior.movimientos.size();
                    i < estado.movimientos.size();
                    i++) {

                MovimientoInventario movimiento =
                        estado.movimientos.get(i);

                String numeroFactura = null;

                if (factura != null) {

                    numeroFactura = factura.numero();
                }

                escribir(
                        "INSERT INTO movimientos "
                        + "(id, producto, cantidad, usuario, "
                        + "motivo, fecha, factura) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                        movimiento.id,
                        movimiento.productoId,
                        movimiento.cantidad,
                        movimiento.usuario,
                        movimiento.motivo,
                        movimiento.fecha,
                        numeroFactura);
            }

            // Confirma los cambios en la base de datos.
            db.commit();

            // Actualiza el estado después de guardar.
            anterior = estado.copia();

        } catch (SQLException ex) {

            // Si alguna operación falla, se revierten
            // los cambios realizados en la transacción.
            try {

                db.rollback();

            } catch (SQLException error) {

                ex.addSuppressed(error);
            }

            throw new IOException(
                    "No fue posible guardar la información.",
                    ex);
        }
    }

    /**
     * Busca una factura utilizando su número.
     *
     * Recupera la información del cliente, la fecha,
     * el usuario responsable y los productos vendidos.
     */
    public List<List<String>> consultar(
            String numero)
            throws IOException, ValidacionException {

        List<List<String>> filas = new ArrayList<>();

        // Relaciona la factura con sus respectivos detalles.
        String sql = """
            SELECT f.fecha,
                   f.comprador,
                   f.usuario,
                   f.total,
                   d.descripcion,
                   d.cantidad,
                   d.precio
            FROM facturas f
            INNER JOIN detalles d
                ON f.numero = d.numero
            WHERE f.numero = ?
            ORDER BY d.producto
            """;

        try (PreparedStatement sentencia =
                db.prepareStatement(sql)) {

            sentencia.setString(1, numero);

            try (ResultSet resultado =
                    sentencia.executeQuery()) {

                while (resultado.next()) {

                    // Agrega los datos generales de la factura
                    // únicamente en la primera fila.
                    if (filas.isEmpty()) {

                        filas.add(List.of(
                                numero,
                                resultado.getString("fecha"),
                                resultado.getString("comprador"),
                                resultado.getString("usuario"),
                                resultado.getBigDecimal("total")
                                        .toPlainString()));
                    }

                    // Recupera la cantidad y el precio.
                    int cantidad =
                            resultado.getInt("cantidad");

                    BigDecimal precio =
                            resultado.getBigDecimal("precio");

                    // Calcula el importe de cada producto.
                    BigDecimal importe =
                            precio.multiply(
                                    BigDecimal.valueOf(cantidad));

                    // Agrega el detalle correspondiente.
                    filas.add(List.of(
                            resultado.getString("descripcion"),
                            String.valueOf(cantidad),
                            precio.toPlainString(),
                            importe.toPlainString()));
                }
            }

            db.commit();

        } catch (SQLException ex) {

            try {

                db.rollback();

            } catch (SQLException error) {

                ex.addSuppressed(error);
            }

            throw new IOException(
                    "Ocurrió un error al consultar la factura.",
                    ex);
        }

        // Informa al usuario cuando la factura no existe.
        if (filas.isEmpty()) {

            throw new ValidacionException(
                    "No existe una factura con el número indicado.");
        }

        return filas;
    }
}