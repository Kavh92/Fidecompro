package fidecompro.servicio;

import fidecompro.modelo.Categoria;
import fidecompro.modelo.Cliente;
import fidecompro.modelo.Entidad;
import fidecompro.modelo.Factura;
import fidecompro.modelo.MovimientoInventario;
import fidecompro.modelo.Producto;
import fidecompro.modelo.Usuario;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Administra las operaciones principales del sistema
 * de inventario y facturación de Fidecompro.
 *
 * Se encarga de validar la información recibida,
 * controlar las sesiones de los usuarios y procesar
 * las operaciones relacionadas con las ventas
 * y el inventario.
 *
 * @author Kenneth
 */
public final class ServicioInventario {

    // Permite almacenar y recuperar la información.
    private final RepositorioDatos repositorio;

    // Almacena las sesiones activas de los usuarios.
    private final Map<String, String> sesiones =
            new HashMap<>();

    // Contiene la información actual del sistema.
    private Estado estado;

    /**
     * Recupera los datos almacenados al iniciar el servidor.
     * Si todavía no existen usuarios, registra el usuario
     * inicial para realizar las pruebas del sistema.
     */
    public ServicioInventario(RepositorioDatos repositorio)
            throws IOException, ClassNotFoundException {

        this.repositorio = repositorio;
        this.estado = repositorio.cargar();

        if (estado.usuarios.isEmpty()) {

            String sal = Claves.nuevaSal();

            String hash = Claves.hash(
                    "Fidecompro2026!", sal);

            Usuario usuario = new Usuario(
                    estado.siguiente++,
                    "caja01",
                    hash,
                    sal);

            estado.usuarios.put(
                    usuario.nombre,
                    usuario);

            repositorio.guardar(estado);
        }
    }

    /**
     * Procesa las solicitudes recibidas desde el servidor.
     *
     * El uso de synchronized permite controlar el acceso
     * a la información compartida cuando varios clientes
     * realizan solicitudes al mismo tiempo.
     */
    public synchronized List<List<String>> ejecutar(
            String comando,
            String token,
            List<String> campos)
            throws ValidacionException, IOException {

        // El inicio de sesión no requiere una sesión previa.
        if ("LOGIN".equals(comando)) {

            return iniciarSesion(campos);
        }

        // Comprueba que el usuario tenga una sesión válida.
        String usuario = sesiones.get(token);

        if (usuario == null) {

            throw new ValidacionException(
                    "La sesión no es válida. Ingrese nuevamente.");
        }

        // Identifica la operación solicitada por el cliente.
        return switch (comando) {

            case "LOGOUT" -> {

                validarCampos(campos, 0);

                sesiones.remove(token);

                yield List.of();
            }

            case "CLIENTES" ->
                buscarClientes(campos);

            case "GUARDAR_CLIENTE" ->
                guardarCliente(campos);

            case "CATEGORIAS" ->
                listarCategorias(campos);

            case "CREAR_CATEGORIA" ->
                crearCategoria(campos);

            case "PRODUCTOS" ->
                buscarProductos(campos);

            case "CREAR_PRODUCTO" ->
                crearProducto(campos);

            case "ENTRADA" ->
                registrarEntrada(campos, usuario);

            case "MOVIMIENTOS" ->
                listarMovimientos(campos);

            case "VENDER" ->
                vender(campos, usuario);

            case "FACTURA" ->
                consultarFactura(campos);

            default ->
                throw new ValidacionException(
                        "Operación desconocida.");
        };
    }

    /**
     * Verifica las credenciales ingresadas por el usuario
     * y genera un identificador de sesión.
     */
    private List<List<String>> iniciarSesion(
            List<String> campos)
            throws ValidacionException {

        validarCampos(campos, 2);

        String nombre = requerido(
                campos.get(0), "Usuario");

        Usuario usuario = estado.usuarios.get(nombre);

        if (usuario == null
                || !usuario.activo
                || !Claves.coincide(
                        campos.get(1),
                        usuario.sal,
                        usuario.hash)) {

            throw new ValidacionException(
                    "Usuario o contraseña incorrectos.");
        }

        // Genera un identificador único para la sesión.
        String token = UUID.randomUUID().toString();

        sesiones.put(token, usuario.nombre);

        return List.of(
                List.of(token, usuario.nombre));
    }

    /**
     * Busca clientes por nombre o identificación.
     * Cuando el criterio está vacío, devuelve todos
     * los clientes registrados.
     */
    private List<List<String>> buscarClientes(
            List<String> campos)
            throws ValidacionException {

        validarCampos(campos, 1);

        String criterio = campos.get(0)
                .trim()
                .toLowerCase(Locale.ROOT);

        List<List<String>> filas = new ArrayList<>();

        for (Cliente cliente : estado.clientes.values()) {

            if (cliente.identificacion
                    .toLowerCase(Locale.ROOT)
                    .contains(criterio)
                    || cliente.nombre
                            .toLowerCase(Locale.ROOT)
                            .contains(criterio)) {

                filas.add(List.of(
                        String.valueOf(cliente.id),
                        cliente.identificacion,
                        cliente.nombre,
                        cliente.telefono,
                        cliente.correo,
                        cliente.direccion,
                        String.valueOf(cliente.activo),
                        etiqueta(cliente)));
            }
        }

        return filas;
    }

    /**
     * Registra un cliente nuevo o actualiza
     * la información de uno existente.
     */
    private List<List<String>> guardarCliente(
            List<String> campos)
            throws ValidacionException, IOException {

        validarCampos(campos, 7);

        int id = entero(campos.get(0));

        String identificacion = requerido(
                campos.get(1), "Identificación");

        String nombre = requerido(
                campos.get(2), "Nombre");

        String telefono = texto(campos.get(3));
        String correo = texto(campos.get(4));
        String direccion = texto(campos.get(5));
        String activo = campos.get(6);

        // Comprueba la estructura del correo electrónico.
        if (!correo.isEmpty()
                && !correo.matches(
                        "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {

            throw new ValidacionException(
                    "El correo no tiene una estructura válida.");
        }

        // Verifica el estado seleccionado.
        if (!"true".equals(activo)
                && !"false".equals(activo)) {

            throw new ValidacionException(
                    "Estado inválido.");
        }

        // Comprueba que el cliente exista al modificarlo.
        if (id != 0 && !estado.clientes.containsKey(id)) {

            throw new ValidacionException(
                    "El cliente ya no existe.");
        }

        // Evita registrar identificaciones duplicadas.
        for (Cliente cliente : estado.clientes.values()) {

            if (cliente.id != id
                    && cliente.identificacion
                            .equalsIgnoreCase(identificacion)) {

                throw new ValidacionException(
                        "La identificación ya está registrada.");
            }
        }

        Estado nuevo = estado.copia();

        // Si el identificador es cero, se crea un cliente.
        if (id == 0) {

            id = nuevo.siguiente++;
        }

        Cliente cliente = new Cliente(
                id,
                identificacion,
                nombre,
                telefono,
                correo,
                direccion,
                Boolean.parseBoolean(activo));

        nuevo.clientes.put(id, cliente);

        publicar(nuevo);

        return List.of(
                List.of(String.valueOf(id)));
    }

    /**
     * Recupera las categorías activas para mostrarlas
     * en el formulario de productos.
     */
    private List<List<String>> listarCategorias(
            List<String> campos)
            throws ValidacionException {

        validarCampos(campos, 0);

        List<List<String>> filas = new ArrayList<>();

        for (Categoria categoria
                : estado.categorias.values()) {

            if (categoria.activo) {

                filas.add(List.of(
                        String.valueOf(categoria.id),
                        etiqueta(categoria),
                        categoria.detalle));
            }
        }

        return filas;
    }

    /**
     * Registra una nueva categoría después de comprobar
     * que su nombre no se encuentre repetido.
     */
    private List<List<String>> crearCategoria(
            List<String> campos)
            throws ValidacionException, IOException {

        validarCampos(campos, 2);

        String nombre = requerido(
                campos.get(0), "Nombre de categoría");

        String detalle = texto(campos.get(1));

        for (Categoria categoria
                : estado.categorias.values()) {

            if (categoria.nombre.equalsIgnoreCase(nombre)) {

                throw new ValidacionException(
                        "La categoría ya está registrada.");
            }
        }

        Estado nuevo = estado.copia();

        int id = nuevo.siguiente++;

        Categoria categoria = new Categoria(
                id, nombre, detalle);

        nuevo.categorias.put(id, categoria);

        publicar(nuevo);

        return List.of(
                List.of(String.valueOf(id)));
    }

    /**
     * Busca productos utilizando su código o nombre.
     * También devuelve el precio y las existencias.
     */
    private List<List<String>> buscarProductos(
            List<String> campos)
            throws ValidacionException {

        validarCampos(campos, 1);

        String criterio = campos.get(0)
                .trim()
                .toLowerCase(Locale.ROOT);

        List<List<String>> filas = new ArrayList<>();

        for (Producto producto
                : estado.productos.values()) {

            if (producto.codigo
                    .toLowerCase(Locale.ROOT)
                    .contains(criterio)
                    || producto.nombre
                            .toLowerCase(Locale.ROOT)
                            .contains(criterio)) {

                filas.add(List.of(
                        String.valueOf(producto.id),
                        producto.codigo,
                        producto.nombre,
                        producto.categoria.nombre,
                        producto.precio.toPlainString(),
                        String.valueOf(producto.existencias),
                        etiqueta(producto)));
            }
        }

        return filas;
    }

    /**
     * Registra un producto nuevo con existencias iniciales
     * en cero. Las unidades se agregan posteriormente
     * mediante las entradas de inventario.
     */
    private List<List<String>> crearProducto(
            List<String> campos)
            throws ValidacionException, IOException {

        validarCampos(campos, 4);

        String codigo = requerido(
                campos.get(0), "Código");

        String nombre = requerido(
                campos.get(1), "Nombre");

        Categoria categoria = estado.categorias.get(
                entero(campos.get(2)));

        // Comprueba que la categoría esté disponible.
        if (categoria == null || !categoria.activo) {

            throw new ValidacionException(
                    "Seleccione una categoría activa.");
        }

        BigDecimal precio;

        // Valida el formato del precio ingresado.
        try {

            precio = new BigDecimal(
                    campos.get(3)
                            .trim()
                            .replace(',', '.'))
                    .setScale(
                            2,
                            RoundingMode.UNNECESSARY);

        } catch (NumberFormatException
                | ArithmeticException ex) {

            throw new ValidacionException(
                    "Ingrese un precio válido con un máximo "
                    + "de dos decimales.");
        }

        // Verifica que el precio sea positivo.
        if (precio.signum() <= 0
                || precio.compareTo(
                        new BigDecimal("999999999.99")) > 0) {

            throw new ValidacionException(
                    "El precio debe ser positivo y menor "
                    + "a mil millones.");
        }

        // Evita registrar códigos duplicados.
        for (Producto producto
                : estado.productos.values()) {

            if (producto.codigo.equalsIgnoreCase(codigo)) {

                throw new ValidacionException(
                        "El código ya está registrado.");
            }
        }

        Estado nuevo = estado.copia();

        int id = nuevo.siguiente++;

        Producto producto = new Producto(
                id,
                codigo,
                nombre,
                categoria,
                precio,
                0);

        nuevo.productos.put(id, producto);

        publicar(nuevo);

        return List.of(
                List.of(String.valueOf(id)));
    }

    /**
     * Registra la entrada de productos al inventario
     * y conserva el motivo del movimiento.
     */
    private List<List<String>> registrarEntrada(
            List<String> campos,
            String usuario)
            throws ValidacionException, IOException {

        validarCampos(campos, 3);

        int id = entero(campos.get(0));

        int cantidad = entero(campos.get(1));

        String motivo = requerido(
                campos.get(2), "Motivo");

        Producto producto = estado.productos.get(id);

        // Verifica que el producto exista.
        if (producto == null || !producto.activo) {

            throw new ValidacionException(
                    "Seleccione un producto activo.");
        }

        // Evita cantidades negativas o iguales a cero.
        if (cantidad <= 0) {

            throw new ValidacionException(
                    "La cantidad debe ser mayor que cero.");
        }

        Producto actualizado;

        try {

            actualizado = producto.conEntrada(cantidad);

        } catch (ArithmeticException ex) {

            throw new ValidacionException(
                    "La cantidad supera el límite permitido.");
        }

        Estado nuevo = estado.copia();

        nuevo.productos.put(id, actualizado);

        // Registra el movimiento de entrada.
        MovimientoInventario movimiento =
                new MovimientoInventario(
                        nuevo.siguiente++,
                        id,
                        cantidad,
                        usuario,
                        motivo);

        nuevo.movimientos.add(movimiento);

        publicar(nuevo);

        return List.of();
    }

    /**
     * Permite consultar el historial de movimientos
     * realizados sobre los productos.
     */
    private List<List<String>> listarMovimientos(
            List<String> campos)
            throws ValidacionException {

        validarCampos(campos, 0);

        List<List<String>> filas = new ArrayList<>();

        for (MovimientoInventario movimiento
                : estado.movimientos) {

            Producto producto = estado.productos.get(
                    movimiento.productoId);

            filas.add(List.of(
                    String.valueOf(movimiento.id),
                    producto.codigo,
                    String.valueOf(movimiento.cantidad),
                    movimiento.usuario,
                    movimiento.fecha.toString(),
                    movimiento.motivo));
        }

        return filas;
    }

    /**
     * Procesa la venta de uno o varios productos.
     *
     * Antes de confirmar la factura se comprueban
     * los datos del cliente, las cantidades solicitadas,
     * los precios y las existencias disponibles.
     */
    private List<List<String>> vender(
            List<String> campos,
            String usuario)
            throws ValidacionException, IOException {

        // Cada producto debe incluir su identificador,
        // cantidad y precio.
        if (campos.size() < 4
                || campos.size() > 301
                || campos.size() % 3 != 1) {

            throw new ValidacionException(
                    "Revise los productos incluidos "
                    + "en la factura.");
        }

        // Recupera el cliente seleccionado.
        int clienteId = entero(campos.get(0));

        Cliente cliente = estado.clientes.get(clienteId);

        // Evita realizar ventas a clientes inactivos.
        if (cliente == null || !cliente.activo) {

            throw new ValidacionException(
                    "Seleccione un cliente activo.");
        }

        // Se trabaja sobre una copia para evitar modificar
        // las existencias antes de confirmar la venta.
        Estado nuevo = estado.copia();

        // Genera el número correspondiente a la factura.
        String numero = "F-" + nuevo.siguiente++;

        List<Factura.Linea> lineas = new ArrayList<>();

        // Permite identificar productos repetidos.
        Set<Integer> utilizados = new HashSet<>();

        // Recorre los productos recibidos desde el cliente.
        for (int i = 1; i < campos.size(); i += 3) {

            int id = entero(campos.get(i));

            int cantidad = entero(campos.get(i + 1));

            String precioRecibido = campos.get(i + 2);

            Producto producto = estado.productos.get(id);

            // Comprueba que el producto esté disponible.
            if (producto == null || !producto.activo) {

                throw new ValidacionException(
                        "El producto seleccionado "
                        + "no está disponible.");
            }

            // Evita procesar dos veces el mismo producto.
            if (!utilizados.add(id)) {

                throw new ValidacionException(
                        "El producto "
                        + producto.nombre
                        + " se encuentra repetido.");
            }

            // Verifica la cantidad solicitada.
            if (cantidad <= 0) {

                throw new ValidacionException(
                        "La cantidad debe ser mayor que cero.");
            }

            // Comprueba que el precio coincida con
            // el registrado actualmente en el servidor.
            if (!producto.precio.toPlainString()
                    .equals(precioRecibido)) {

                throw new ValidacionException(
                        "El precio de "
                        + producto.nombre
                        + " ha cambiado. Revise la factura.");
            }

            // Evita vender más unidades de las disponibles.
            if (cantidad > producto.existencias) {

                throw new ValidacionException(
                        "Existencias insuficientes para "
                        + producto.nombre
                        + ". Solamente quedan "
                        + producto.existencias
                        + " unidades.");
            }

            // Agrega el producto al detalle de la factura.
            Factura.Linea linea = new Factura.Linea(
                    producto,
                    cantidad);

            lineas.add(linea);

            // Descuenta las unidades vendidas.
            Producto actualizado =
                    producto.conEntrada(-cantidad);

            nuevo.productos.put(id, actualizado);

            // Registra la salida del inventario.
            MovimientoInventario movimiento =
                    new MovimientoInventario(
                            nuevo.siguiente++,
                            id,
                            -cantidad,
                            usuario,
                            "Venta " + numero);

            nuevo.movimientos.add(movimiento);
        }

        // Crea la factura con los productos seleccionados.
        Factura factura = new Factura(
                numero,
                cliente,
                usuario,
                List.copyOf(lineas));

        // Guarda la factura y los movimientos dentro
        // de una misma transacción.
        repositorio.guardar(nuevo, factura);

        // Actualiza el inventario después de confirmar
        // que la información se guardó correctamente.
        estado = nuevo;

        return List.of(List.of(numero));
    }

    /**
     * Busca una factura registrada anteriormente
     * utilizando su número de identificación.
     */
    private List<List<String>> consultarFactura(
            List<String> campos)
            throws ValidacionException, IOException {

        validarCampos(campos, 1);

        String numero = requerido(
                campos.get(0),
                "Número de factura");

        numero = numero.toUpperCase(Locale.ROOT);

        return repositorio.consultar(numero);
    }

    /**
     * Guarda los cambios realizados y actualiza
     * la información disponible en memoria.
     */
    private void publicar(Estado nuevo)
            throws IOException {

        repositorio.guardar(nuevo);

        estado = nuevo;
    }

    /**
     * Comprueba que se reciban todos los campos
     * necesarios para procesar una solicitud.
     */
    private static void validarCampos(
            List<String> campos,
            int cantidad)
            throws ValidacionException {

        if (campos.size() != cantidad) {

            throw new ValidacionException(
                    "Solicitud incompleta.");
        }
    }

    /**
     * Verifica que los campos obligatorios
     * contengan información.
     */
    private static String requerido(
            String valor,
            String campo)
            throws ValidacionException {

        String resultado = texto(valor);

        if (resultado.isEmpty()) {

            throw new ValidacionException(
                    campo + " es obligatorio.");
        }

        return resultado;
    }

    /**
     * Elimina los espacios innecesarios y comprueba
     * la longitud de los textos ingresados.
     */
    private static String texto(String valor)
            throws ValidacionException {

        if (valor.length() > 250) {

            throw new ValidacionException(
                    "El campo supera los 250 caracteres.");
        }

        return valor.trim();
    }

    /**
     * Convierte los valores recibidos a números enteros
     * y controla los errores de formato.
     */
    private static int entero(String valor)
            throws ValidacionException {

        try {

            return Integer.parseInt(valor.trim());

        } catch (NumberFormatException ex) {

            throw new ValidacionException(
                    "Ingrese una cantidad o identificador "
                    + "entero válido.");
        }
    }

    /**
     * Obtiene la descripción de una entidad para
     * mostrarla en la interfaz gráfica.
     */
    private static String etiqueta(Entidad entidad) {

        return entidad.descripcion();
    }
}