package fidecompro.cliente;

import fidecompro.red.Conexion;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import java.io.File;
import java.io.IOException;

import java.math.BigDecimal;

import java.net.ConnectException;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;

import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/**
 * Interfaz gráfica del sistema Fidecompro.
 *
 * Permite administrar clientes, productos, inventario y facturas mediante una
 * conexión con el servidor.
 *
 * @author Kenneth
 */
public final class ClienteApp extends JPanel {

    private static final long serialVersionUID = 1L;

    // Configuración de la conexión con el servidor.
    private final Conexion conexion = new Conexion(
            System.getProperty("fidecompro.host", "localhost"),
            Integer.getInteger("fidecompro.puerto", 5050));

    // Colores utilizados en las pantallas.
    private final Color azul = new Color(30, 54, 78);
    private final Color fondo = new Color(240, 245, 248);

    private final JLabel estado = new JLabel(" ");

    // Información de la sesión actual.
    private String token = "";
    private String usuario = "";

    private boolean ocupado = false;
    private boolean borrador = false;

    private JPanel cuerpo;
    private JFrame ventana;

    /**
     * Inicializa la aplicación y muestra la pantalla de inicio de sesión.
     */
    public ClienteApp() {

        setPreferredSize(new Dimension(1100, 720));

        ingreso();
    }

    /**
     * Prepara la estructura general de cada pantalla.
     */
    private void pantalla(String titulo) {

        removeAll();

        setLayout(new BorderLayout());

        String encabezadoTexto
                = "  Fidecompro     |     " + titulo;

        if (!usuario.isEmpty()) {

            encabezadoTexto
                    += "                    Usuario: " + usuario;
        }

        JLabel encabezado = new JLabel(encabezadoTexto);

        encabezado.setOpaque(true);
        encabezado.setBackground(azul);
        encabezado.setForeground(Color.WHITE);

        encabezado.setFont(
                new Font("SansSerif", Font.BOLD, 19));

        encabezado.setPreferredSize(
                new Dimension(0, 65));

        add(encabezado, BorderLayout.NORTH);

        cuerpo = new JPanel(new BorderLayout(12, 12));

        cuerpo.setBorder(
                new EmptyBorder(22, 25, 22, 25));

        cuerpo.setBackground(fondo);

        add(cuerpo, BorderLayout.CENTER);

        estado.setText(" ");

        estado.setBorder(
                new EmptyBorder(8, 25, 12, 15));

        add(estado, BorderLayout.SOUTH);

        revalidate();
        repaint();
    }

    /**
     * Crea un panel para organizar los botones.
     */
    private JPanel botones() {

        JPanel panel = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 10, 8));

        panel.setOpaque(false);

        return panel;
    }

    /**
     * Crea un botón y asigna la acción correspondiente.
     */
    private JButton boton(
            JPanel panel,
            String texto,
            Runnable tarea) {

        JButton boton = new JButton(texto);

        boton.setBackground(azul);
        boton.setForeground(Color.WHITE);

        boton.addActionListener(evento -> {

            if (!ocupado) {

                tarea.run();
            }
        });

        panel.add(boton);

        return boton;
    }

    /**
     * Organiza los campos de los formularios.
     */
    private JPanel formulario(
            String[] etiquetas,
            JComponent... campos) {

        JPanel formulario = new JPanel(
                new GridLayout(0, 2, 16, 8));

        formulario.setOpaque(false);

        for (int i = 0; i < etiquetas.length; i++) {

            JPanel celda = new JPanel(
                    new BorderLayout(4, 4));

            celda.setOpaque(false);

            JLabel etiqueta = new JLabel(etiquetas[i]);

            etiqueta.setLabelFor(campos[i]);

            celda.add(etiqueta, BorderLayout.NORTH);

            celda.add(campos[i], BorderLayout.CENTER);

            formulario.add(celda);
        }

        return formulario;
    }

    /**
     * Ejecuta las solicitudes al servidor en segundo plano para evitar que la
     * interfaz gráfica se bloquee.
     */
    private <T> void trabajar(
            Callable<T> tarea,
            Consumer<T> exito) {

        if (ocupado) {

            return;
        }

        ocupado = true;

        estado.setText("Procesando solicitud...");

        if (ventana != null) {

            ventana.getGlassPane().setCursor(
                    Cursor.getPredefinedCursor(
                            Cursor.WAIT_CURSOR));

            ventana.getGlassPane().setVisible(true);
        }

        new SwingWorker<T, Void>() {

            @Override
            protected T doInBackground() throws Exception {

                return tarea.call();
            }

            @Override
            protected void done() {

                ocupado = false;

                if (ventana != null) {

                    ventana.getGlassPane().setVisible(false);
                }

                try {

                    T resultado = get();

                    estado.setText(
                            "Operación completada correctamente.");

                    exito.accept(resultado);

                } catch (Exception ex) {

                    Throwable causa = ex.getCause() == null
                            ? ex : ex.getCause();

                    String mensaje = causa.getMessage();

                    if (causa instanceof ConnectException) {

                        mensaje = "No hay conexión con el servidor. "
                                + "Inícielo y vuelva a intentar.";
                    }

                    if (mensaje == null) {

                        mensaje = "No fue posible completar "
                                + "la operación.";
                    }

                    estado.setText(mensaje);

                    JOptionPane.showMessageDialog(
                            ClienteApp.this,
                            mensaje,
                            "Revise los datos o la conexión",
                            JOptionPane.WARNING_MESSAGE);
                }
            }

        }.execute();
    }

    /**
     * Muestra el formulario de inicio de sesión.
     */
    private void ingreso() {

        pantalla("Ingreso al sistema");

        JTextField nombre = new JTextField("caja01");

        JPasswordField clave = new JPasswordField();

        JPanel caja = new JPanel(
                new BorderLayout(10, 20));

        caja.setBorder(
                new EmptyBorder(100, 220, 150, 220));

        caja.setOpaque(false);

        caja.add(formulario(
                new String[]{"Usuario", "Contraseña"},
                nombre, clave),
                BorderLayout.NORTH);

        JPanel acciones = botones();

        JButton entrar = boton(
                acciones, "Ingresar", () -> {

                    String nombreIngresado = nombre.getText();

                    String claveIngresada
                    = new String(clave.getPassword());

                    clave.setText("");

                    trabajar(
                            () -> conexion.pedir(
                                    "LOGIN",
                                    "",
                                    nombreIngresado,
                                    claveIngresada),
                            resultado -> {

                                token = resultado.get(0).get(0);

                                usuario = resultado.get(0).get(1);

                                menu();
                            });
                });

        nombre.addActionListener(
                evento -> entrar.doClick());

        clave.addActionListener(
                evento -> entrar.doClick());

        caja.add(acciones, BorderLayout.CENTER);

        cuerpo.add(caja, BorderLayout.CENTER);

        revalidate();
    }

    /**
     * Muestra las opciones disponibles después de iniciar sesión correctamente.
     */
    private void menu() {

        pantalla("Menú principal");

        JPanel opciones = new JPanel(
                new GridLayout(3, 2, 20, 20));

        opciones.setOpaque(false);

        boton(opciones, "Clientes", this::clientes);

        boton(opciones,
                "Productos e inventario",
                this::productos);

        boton(opciones,
                "Nueva factura",
                this::venta);

        boton(opciones,
                "Consulta de facturas",
                this::consultar);

        boton(opciones,
                "Movimientos de inventario",
                this::movimientos);

        boton(opciones,
                "Cerrar sesión",
                () -> salir(false));

        cuerpo.add(
                new JLabel("Seleccione una opción."),
                BorderLayout.NORTH);

        cuerpo.add(opciones, BorderLayout.CENTER);

        revalidate();
        repaint();
    }

    /**
     * Solicita confirmación cuando existe una factura pendiente.
     */
    private boolean descartar() {

        if (!borrador) {

            return true;
        }

        int respuesta = JOptionPane.showConfirmDialog(
                this,
                "¿Desea descartar la factura en preparación?",
                "Factura pendiente",
                JOptionPane.YES_NO_OPTION);

        return respuesta == JOptionPane.YES_OPTION;
    }

    /**
     * Finaliza la sesión del usuario en el servidor.
     */
    private void salir(boolean cerrar) {

        if (!descartar()) {

            return;
        }

        trabajar(
                () -> conexion.pedir("LOGOUT", token),
                resultado -> {

                    token = "";
                    usuario = "";
                    borrador = false;

                    if (cerrar && ventana != null) {

                        ventana.dispose();

                    } else {

                        ingreso();
                    }
                });
    }

    /**
     * Crea un modelo de tabla de solo lectura.
     */
    private DefaultTableModel modelo(String... columnas) {

        return new DefaultTableModel(columnas, 0) {

            @Override
            public boolean isCellEditable(
                    int fila,
                    int columna) {

                return false;
            }
        };
    }

    /**
     * Configura las tablas utilizadas en la aplicación.
     */
    private JTable tabla(DefaultTableModel modelo) {

        JTable tabla = new JTable(modelo);

        tabla.setRowHeight(27);

        tabla.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION);

        tabla.setAutoCreateRowSorter(true);

        tabla.getTableHeader().setReorderingAllowed(false);

        return tabla;
    }

    /**
     * Permite registrar, buscar y modificar clientes.
     */
    private void clientes() {

        pantalla("Registro de clientes");

        JTextField identificacion = new JTextField();
        JTextField nombre = new JTextField();
        JTextField telefono = new JTextField();
        JTextField correo = new JTextField();
        JTextField direccion = new JTextField();
        JTextField buscar = new JTextField();

        JComboBox<String> activo = new JComboBox<>(
                new String[]{"Activo", "Inactivo"});

        JPanel arriba = new JPanel(
                new BorderLayout(10, 10));

        arriba.setOpaque(false);

        arriba.add(formulario(
                new String[]{
                    "Identificación *",
                    "Nombre completo *",
                    "Teléfono",
                    "Correo",
                    "Dirección",
                    "Estado",
                    "Buscar por identificación o nombre"
                },
                identificacion,
                nombre,
                telefono,
                correo,
                direccion,
                activo,
                buscar),
                BorderLayout.CENTER);

        String[] columnas = {
            "ID",
            "Identificación",
            "Nombre",
            "Teléfono",
            "Correo",
            "Dirección",
            "Estado"
        };

        DefaultTableModel modelo = modelo(columnas);

        JTable tabla = tabla(modelo);

        int[] seleccionado = {0};

        // Limpia los campos del formulario.
        Runnable limpiar = () -> {

            seleccionado[0] = 0;

            identificacion.setText("");
            nombre.setText("");
            telefono.setText("");
            correo.setText("");
            direccion.setText("");

            activo.setSelectedIndex(0);

            tabla.clearSelection();
        };

        // Recupera los clientes desde el servidor.
        Runnable cargar = () -> {

            String consulta = buscar.getText();

            trabajar(
                    () -> conexion.pedir(
                            "CLIENTES", token, consulta),
                    resultado -> {

                        limpiar.run();

                        modelo.setRowCount(0);

                        for (List<String> datos : resultado) {

                            Object[] fila = datos
                                    .subList(0, 7)
                                    .toArray();

                            fila[6] = Boolean.parseBoolean(
                                    datos.get(6))
                            ? "Activo" : "Inactivo";

                            modelo.addRow(fila);
                        }

                        if (resultado.isEmpty()) {

                            estado.setText(
                                    "No se encontraron clientes.");
                        }
                    });
        };

        // Recupera los datos del cliente seleccionado.
        tabla.getSelectionModel()
                .addListSelectionListener(evento -> {

                    if (evento.getValueIsAdjusting()
                            || tabla.getSelectedRow() < 0) {

                        return;
                    }

                    int fila = tabla.convertRowIndexToModel(
                            tabla.getSelectedRow());

                    seleccionado[0] = Integer.parseInt(
                            modelo.getValueAt(fila, 0).toString());

                    identificacion.setText(
                            modelo.getValueAt(fila, 1).toString());

                    nombre.setText(
                            modelo.getValueAt(fila, 2).toString());

                    telefono.setText(
                            modelo.getValueAt(fila, 3).toString());

                    correo.setText(
                            modelo.getValueAt(fila, 4).toString());

                    direccion.setText(
                            modelo.getValueAt(fila, 5).toString());

                    activo.setSelectedIndex(
                            modelo.getValueAt(fila, 6)
                                    .equals("Activo") ? 0 : 1);
                });

        JPanel acciones = botones();

        boton(acciones, "Guardar nuevo", ()
                -> guardarCliente(
                        0,
                        identificacion,
                        nombre,
                        telefono,
                        correo,
                        direccion,
                        activo,
                        cargar));

        boton(acciones, "Editar seleccionado", () -> {

            if (seleccionado[0] == 0) {

                aviso("Seleccione un cliente en la tabla.");

                return;
            }

            guardarCliente(
                    seleccionado[0],
                    identificacion,
                    nombre,
                    telefono,
                    correo,
                    direccion,
                    activo,
                    cargar);
        });

        boton(acciones, "Buscar", cargar);

        boton(acciones, "Limpiar", limpiar);

        boton(acciones, "Volver", this::menu);

        arriba.add(acciones, BorderLayout.SOUTH);

        cuerpo.add(arriba, BorderLayout.NORTH);

        cuerpo.add(
                new JScrollPane(tabla),
                BorderLayout.CENTER);

        revalidate();

        cargar.run();
    }

    /**
     * Envía al servidor la información del cliente.
     */
    private void guardarCliente(
            int id,
            JTextField identificacion,
            JTextField nombre,
            JTextField telefono,
            JTextField correo,
            JTextField direccion,
            JComboBox<String> activo,
            Runnable luego) {

        String[] parametros = {
            String.valueOf(id),
            identificacion.getText(),
            nombre.getText(),
            telefono.getText(),
            correo.getText(),
            direccion.getText(),
            String.valueOf(
            activo.getSelectedIndex() == 0)
        };

        trabajar(
                () -> conexion.pedir(
                        "GUARDAR_CLIENTE",
                        token,
                        parametros),
                resultado -> luego.run());
    }

    /**
     * Representa una opción de la lista de categorías.
     */
    private record Opcion(String id, String nombre) {

        @Override
        public String toString() {

            return nombre;
        }
    }

    /**
     * Administra las categorías, los productos y las entradas de inventario.
     */
    private void productos() {

        pantalla("Productos e inventario");

        JTextField codigo = new JTextField();
        JTextField nombre = new JTextField();
        JTextField precio = new JTextField();
        JTextField buscar = new JTextField();

        JComboBox<Opcion> categorias = new JComboBox<>();

        JPanel arriba = new JPanel(
                new BorderLayout(10, 10));

        arriba.setOpaque(false);

        arriba.add(formulario(
                new String[]{
                    "Código *",
                    "Nombre *",
                    "Categoría *",
                    "Precio unitario en colones *",
                    "Buscar por código o nombre"
                },
                codigo,
                nombre,
                categorias,
                precio,
                buscar),
                BorderLayout.CENTER);

        String[] columnas = {
            "ID",
            "Código",
            "Nombre",
            "Categoría",
            "Precio",
            "Existencias"
        };

        DefaultTableModel modelo = modelo(columnas);

        JTable tabla = tabla(modelo);

        // Recupera los productos registrados.
        Runnable cargar = () -> {

            String consulta = buscar.getText();

            trabajar(
                    () -> conexion.pedir(
                            "PRODUCTOS", token, consulta),
                    resultado -> {

                        tabla.clearSelection();

                        modelo.setRowCount(0);

                        for (List<String> fila : resultado) {

                            modelo.addRow(
                                    fila.subList(0, 6).toArray());
                        }

                        if (resultado.isEmpty()) {

                            estado.setText(
                                    "No se encontraron productos.");
                        }
                    });
        };

        // Recupera las categorías disponibles.
        Consumer<String> cargarCategorias = seleccion
                -> trabajar(
                        () -> conexion.pedir(
                                "CATEGORIAS", token),
                        resultado -> {

                            categorias.removeAllItems();

                            for (List<String> fila : resultado) {

                                Opcion opcion = new Opcion(
                                        fila.get(0),
                                        fila.get(1));

                                categorias.addItem(opcion);

                                if (opcion.id().equals(seleccion)) {

                                    categorias.setSelectedItem(
                                            opcion);
                                }
                            }

                            cargar.run();
                        });

        JPanel acciones = botones();

        // Registra un nuevo producto.
        boton(acciones, "Guardar producto", () -> {

            Opcion categoria
                    = (Opcion) categorias.getSelectedItem();

            if (categoria == null) {

                aviso("Registre una categoría primero.");

                return;
            }

            String codigoIngresado = codigo.getText();
            String nombreIngresado = nombre.getText();
            String precioIngresado = precio.getText();

            trabajar(
                    () -> conexion.pedir(
                            "CREAR_PRODUCTO",
                            token,
                            codigoIngresado,
                            nombreIngresado,
                            categoria.id(),
                            precioIngresado),
                    resultado -> {

                        codigo.setText("");
                        nombre.setText("");
                        precio.setText("");

                        buscar.setText("");

                        cargar.run();
                    });
        });

        // Registra una nueva categoría.
        boton(acciones, "Nueva categoría", () -> {

            JTextField nombreCategoria = new JTextField();
            JTextField descripcion = new JTextField();

            JPanel campos = formulario(
                    new String[]{
                        "Nombre *",
                        "Descripción"
                    },
                    nombreCategoria,
                    descripcion);

            int respuesta = JOptionPane.showConfirmDialog(
                    this,
                    campos,
                    "Nueva categoría",
                    JOptionPane.OK_CANCEL_OPTION);

            if (respuesta == JOptionPane.OK_OPTION) {

                String nombreIngresado
                        = nombreCategoria.getText();

                String descripcionIngresada
                        = descripcion.getText();

                trabajar(
                        () -> conexion.pedir(
                                "CREAR_CATEGORIA",
                                token,
                                nombreIngresado,
                                descripcionIngresada),
                        resultado
                        -> cargarCategorias.accept(
                                resultado.get(0).get(0)));
            }
        });

        // Registra las unidades recibidas en inventario.
        boton(acciones, "Registrar entrada", () -> {

            int seleccion = tabla.getSelectedRow();

            if (seleccion < 0) {

                aviso("Seleccione un producto.");

                return;
            }

            int fila = tabla.convertRowIndexToModel(
                    seleccion);

            String productoId
                    = modelo.getValueAt(fila, 0).toString();

            JTextField cantidad = new JTextField();

            JTextField motivo = new JTextField();

            JPanel campos = formulario(
                    new String[]{
                        "Producto",
                        "Existencias actuales",
                        "Cantidad recibida *",
                        "Motivo *"
                    },
                    new JLabel(
                            modelo.getValueAt(fila, 2).toString()),
                    new JLabel(
                            modelo.getValueAt(fila, 5).toString()),
                    cantidad,
                    motivo);

            int respuesta = JOptionPane.showConfirmDialog(
                    this,
                    campos,
                    "Entrada de inventario",
                    JOptionPane.OK_CANCEL_OPTION);

            if (respuesta == JOptionPane.OK_OPTION) {

                String cantidadIngresada = cantidad.getText();

                String motivoIngresado = motivo.getText();

                trabajar(
                        () -> conexion.pedir(
                                "ENTRADA",
                                token,
                                productoId,
                                cantidadIngresada,
                                motivoIngresado),
                        resultado -> cargar.run());
            }
        });

        boton(acciones, "Buscar", cargar);

        boton(acciones, "Volver", this::menu);

        arriba.add(acciones, BorderLayout.SOUTH);

        cuerpo.add(arriba, BorderLayout.NORTH);

        cuerpo.add(
                new JScrollPane(tabla),
                BorderLayout.CENTER);

        revalidate();

        cargarCategorias.accept("");
    }

    /**
     * Muestra el historial de entradas y salidas.
     */
    private void movimientos() {

        pantalla("Movimientos de inventario");

        DefaultTableModel modelo = modelo(
                "ID",
                "Código producto",
                "Cantidad",
                "Usuario",
                "Fecha",
                "Motivo");

        cuerpo.add(
                new JScrollPane(tabla(modelo)),
                BorderLayout.CENTER);

        JPanel acciones = botones();

        boton(acciones, "Volver", this::menu);

        cuerpo.add(acciones, BorderLayout.SOUTH);

        revalidate();

        trabajar(
                () -> conexion.pedir(
                        "MOVIMIENTOS", token),
                resultado -> {

                    for (List<String> fila : resultado) {

                        modelo.addRow(fila.toArray());
                    }
                });
    }

    /**
     * Representa un cliente o producto seleccionado durante la preparación de
     * una factura.
     */
    private record SeleccionVenta(List<String> datos) {

        @Override
        public String toString() {

            return datos.get(1) + " - " + datos.get(2);
        }

        public String id() {

            return datos.get(0);
        }
    }

    /**
     * Busca los clientes y productos que se utilizarán durante el proceso de
     * facturación.
     */
    private void buscar(
            String tipo,
            JComboBox<SeleccionVenta> lista) {

        String filtro = JOptionPane.showInputDialog(
                this,
                "Ingrese el nombre o código.\n"
                + "Deje el espacio vacío para consultar todos.");

        if (filtro == null) {

            return;
        }

        trabajar(
                () -> conexion.pedir(
                        tipo, token, filtro),
                filas -> {

                    lista.removeAllItems();

                    for (List<String> fila : filas) {

                        // Solamente permite clientes activos.
                        if (!tipo.equals("CLIENTES")
                        || Boolean.parseBoolean(
                                fila.get(6))) {

                            lista.addItem(
                                    new SeleccionVenta(fila));
                        }
                    }

                    if (lista.getItemCount() == 0) {

                        estado.setText(
                                "No se encontraron resultados.");
                    }
                });
    }

    /**
     * Permite preparar y confirmar una nueva factura. El inventario se
     * actualiza únicamente cuando el servidor confirma la venta.
     */
    private void venta() {

        pantalla("Nueva factura");

        JComboBox<SeleccionVenta> clientes
                = new JComboBox<>();

        JComboBox<SeleccionVenta> productos
                = new JComboBox<>();

        JTextField cantidad = new JTextField("1", 5);

        JLabel total = new JLabel("Total: ₡0.00");

        total.setFont(
                new Font("SansSerif", Font.BOLD, 18));

        JPanel arriba = new JPanel(
                new BorderLayout());

        arriba.setOpaque(false);

        arriba.add(formulario(
                new String[]{
                    "Cliente",
                    "Producto"
                },
                clientes,
                productos),
                BorderLayout.CENTER);

        JPanel controles = botones();

        boton(controles,
                "Buscar cliente",
                () -> buscar("CLIENTES", clientes));

        boton(controles,
                "Buscar producto",
                () -> buscar("PRODUCTOS", productos));

        controles.add(new JLabel("Cantidad"));

        controles.add(cantidad);

        arriba.add(controles, BorderLayout.SOUTH);

        cuerpo.add(arriba, BorderLayout.NORTH);

        DefaultTableModel modelo = modelo(
                "Producto",
                "Cantidad",
                "Precio unitario (₡)",
                "Importe (₡)");

        JTable tabla = tabla(modelo);

        cuerpo.add(
                new JScrollPane(tabla),
                BorderLayout.CENTER);

        // Conserva los productos de la factura en preparación.
        Map<String, SeleccionVenta> cesta
                = new LinkedHashMap<>();

        // Almacena las cantidades de cada producto.
        Map<String, Integer> unidades
                = new HashMap<>();

        // Actualiza los importes y el total de la factura.
        Runnable actualizar = () -> {

            modelo.setRowCount(0);

            BigDecimal suma = BigDecimal.ZERO;

            for (SeleccionVenta producto : cesta.values()) {

                int numeroUnidades
                        = unidades.get(producto.id());

                BigDecimal precio = new BigDecimal(
                        producto.datos().get(4));

                BigDecimal importe = precio.multiply(
                        BigDecimal.valueOf(numeroUnidades));

                suma = suma.add(importe);

                modelo.addRow(new Object[]{
                    producto,
                    numeroUnidades,
                    precio,
                    importe
                });
            }

            total.setText(
                    "Total: ₡" + suma.toPlainString());

            borrador = !cesta.isEmpty();
        };

        // Agrega productos al borrador de la factura.
        boton(controles, "Agregar", () -> {

            SeleccionVenta producto
                    = (SeleccionVenta) productos.getSelectedItem();

            if (producto == null) {

                aviso("Seleccione un producto.");

                return;
            }

            try {

                int numeroUnidades = Integer.parseInt(
                        cantidad.getText().trim());

                if (numeroUnidades <= 0) {

                    throw new NumberFormatException();
                }

                if (cesta.size() >= 100
                        && !cesta.containsKey(producto.id())) {

                    aviso("Se permiten hasta 100 productos "
                            + "diferentes por factura.");

                    return;
                }

                // Acumula la cantidad cuando el producto
                // ya se encuentra en la factura.
                unidades.merge(
                        producto.id(),
                        numeroUnidades,
                        Math::addExact);

                cesta.put(producto.id(), producto);

                actualizar.run();

                cantidad.setText("1");

            } catch (NumberFormatException
                    | ArithmeticException ex) {

                aviso("Ingrese una cantidad entera positiva "
                        + "dentro del rango permitido.");
            }
        });

        // Elimina el producto seleccionado del borrador.
        boton(controles, "Quitar", () -> {

            int seleccion = tabla.getSelectedRow();

            if (seleccion < 0) {

                aviso("Seleccione un producto de la factura.");

                return;
            }

            SeleccionVenta producto
                    = (SeleccionVenta) tabla.getValueAt(
                            seleccion, 0);

            cesta.remove(producto.id());

            unidades.remove(producto.id());

            actualizar.run();
        });

        JPanel pie = botones();

        pie.add(total);

        // Solicita al servidor la confirmación de la venta.
        boton(pie, "Confirmar venta", () -> {

            SeleccionVenta cliente
                    = (SeleccionVenta) clientes.getSelectedItem();

            if (cliente == null) {

                aviso("Seleccione un cliente.");

                return;
            }

            if (cesta.isEmpty()) {

                aviso("Agregue al menos un producto.");

                return;
            }

            int respuesta = JOptionPane.showConfirmDialog(
                    this,
                    "¿Desea confirmar la venta?\n"
                    + "Cliente: " + cliente + "\n"
                    + total.getText(),
                    "Confirmar factura",
                    JOptionPane.YES_NO_OPTION);

            if (respuesta != JOptionPane.YES_OPTION) {

                return;
            }

            List<String> campos = new ArrayList<>();

            campos.add(cliente.id());

            // Prepara los datos que recibirá el servidor.
            for (SeleccionVenta producto : cesta.values()) {

                campos.add(producto.id());

                campos.add(
                        unidades.get(producto.id()).toString());

                campos.add(
                        producto.datos().get(4));
            }

            String[] parametros
                    = campos.toArray(String[]::new);

            trabajar(
                    () -> conexion.pedir(
                            "VENDER",
                            token,
                            parametros),
                    resultado -> {

                        borrador = false;

                        String numero
                        = resultado.get(0).get(0);

                        menu();

                        aviso("Venta registrada correctamente.\n"
                                + "Número de factura: " + numero);

                        mostrar(numero);
                    });
        });

        // Cancela el borrador sin modificar el inventario.
        boton(pie, "Cancelar", () -> {

            if (descartar()) {

                borrador = false;

                menu();
            }
        });

        boton(pie,
                "Cerrar sesión",
                () -> salir(false));

        cuerpo.add(pie, BorderLayout.SOUTH);

        revalidate();
        repaint();
    }

    /**
     * Solicita el número de factura que se desea consultar.
     */
    private void consultar() {

        String numero = JOptionPane.showInputDialog(
                this,
                "Ingrese el número de factura.\n"
                + "Ejemplo: F-6");

        if (numero != null) {

            if (numero.trim().isEmpty()) {

                aviso("Ingrese un número de factura.");

                return;
            }

            mostrar(numero.trim());
        }
    }

    /**
     * Recupera la factura desde el servidor y muestra la información
     * correspondiente a la venta.
     */
    private void mostrar(String numero) {

        trabajar(
                () -> conexion.pedir(
                        "FACTURA", token, numero),
                filas -> {

                    List<String> factura = filas.get(0);

                    pantalla("Factura " + factura.get(0));

                    StringBuilder texto = new StringBuilder();

                    texto.append("FIDECOMPRO\n");
                    texto.append("Comprobante de venta\n\n");

                    texto.append("Factura: ")
                            .append(factura.get(0))
                            .append("\n");

                    texto.append("Fecha: ")
                            .append(factura.get(1))
                            .append("\n");

                    texto.append("Cliente: ")
                            .append(factura.get(2))
                            .append("\n");

                    texto.append("Usuario: ")
                            .append(factura.get(3))
                            .append("\n\n");

                    texto.append("DETALLE DE LA COMPRA\n\n");

                    // Recorre los productos de la factura.
                    for (int i = 1; i < filas.size(); i++) {

                        List<String> linea = filas.get(i);

                        texto.append("Producto: ")
                                .append(linea.get(0))
                                .append("\n");

                        texto.append("Cantidad: ")
                                .append(linea.get(1))
                                .append("\n");

                        texto.append("Precio unitario: ₡")
                                .append(linea.get(2))
                                .append("\n");

                        texto.append("Importe: ₡")
                                .append(linea.get(3))
                                .append("\n\n");
                    }

                    texto.append("TOTAL: ₡")
                            .append(factura.get(4))
                            .append("\n\n");

                    texto.append(
                            "Gracias por su compra.\n");

                    texto.append(
                            "Comprobante académico "
                            + "sin valor tributario.");

                    JTextArea vista = new JTextArea(
                            texto.toString());

                    vista.setEditable(false);

                    vista.setFont(
                            new Font(
                                    "SansSerif",
                                    Font.PLAIN,
                                    17));

                    vista.setBorder(
                            new EmptyBorder(20, 20, 20, 20));

                    vista.setCaretPosition(0);

                    cuerpo.add(
                            new JScrollPane(vista),
                            BorderLayout.CENTER);

                    JPanel pie = botones();

                    boton(pie,
                            "Exportar TXT",
                            () -> exportar(
                                    factura.get(0),
                                    texto.toString()));

                    boton(pie,
                            "Menú principal",
                            this::menu);

                    cuerpo.add(pie, BorderLayout.SOUTH);

                    revalidate();
                    repaint();
                });
    }

    /**
     * Permite guardar una factura confirmada en un archivo de texto.
     *
     * Si ocurre un error, el usuario puede intentar nuevamente sin registrar
     * otra venta.
     */
    private void exportar(
            String numero,
            String contenido) {

        JFileChooser dialogo = new JFileChooser();

        dialogo.setDialogTitle(
                "Guardar comprobante de venta");

        dialogo.setSelectedFile(
                new File(numero + ".txt"));

        int respuesta = dialogo.showSaveDialog(this);

        if (respuesta != JFileChooser.APPROVE_OPTION) {

            return;
        }

        Path ruta = dialogo.getSelectedFile().toPath();

        // Comprueba que el archivo tenga extensión TXT.
        if (!ruta.getFileName()
                .toString()
                .toLowerCase(Locale.ROOT)
                .endsWith(".txt")) {

            ruta = ruta.resolveSibling(
                    ruta.getFileName() + ".txt");
        }

        // Solicita confirmación antes de reemplazar un archivo.
        if (Files.exists(ruta)) {

            int confirmar = JOptionPane.showConfirmDialog(
                    this,
                    "El archivo ya existe.\n"
                    + "¿Desea reemplazarlo?",
                    "Guardar comprobante",
                    JOptionPane.YES_NO_OPTION);

            if (confirmar != JOptionPane.YES_OPTION) {

                return;
            }
        }

        try {

            Files.writeString(ruta, contenido);

            estado.setText("Archivo guardado en " + ruta);

            aviso("El comprobante se guardó correctamente.");

        } catch (IOException ex) {

            aviso("No fue posible guardar el archivo.\n"
                    + "Intente nuevamente en otra carpeta.");
        }
    }

    /**
     * Muestra mensajes informativos al usuario.
     */
    private void aviso(String mensaje) {

        JOptionPane.showMessageDialog(
                this,
                mensaje,
                "Fidecompro",
                JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Inicia la aplicación cliente.
     */
    public static void main(String[] args) {

        SwingUtilities.invokeLater(() -> {

            try {

                UIManager.setLookAndFeel(
                        UIManager.getCrossPlatformLookAndFeelClassName());

            } catch (Exception ex) {

                System.out.println(
                        "Se utilizará la apariencia predeterminada.");
            }

            ClienteApp aplicacion = new ClienteApp();

            JFrame ventana = new JFrame(
                    "Fidecompro | Inventario y facturación");

            aplicacion.ventana = ventana;

            ventana.setContentPane(aplicacion);

            ventana.setMinimumSize(
                    new Dimension(980, 650));

            ventana.pack();

            ventana.setLocationRelativeTo(null);

            ventana.setDefaultCloseOperation(
                    JFrame.DO_NOTHING_ON_CLOSE);

            // Controla el cierre de la aplicación.
            ventana.addWindowListener(new WindowAdapter() {

                @Override
                public void windowClosing(WindowEvent evento) {

                    if (aplicacion.ocupado) {

                        return;
                    }

                    if (aplicacion.token.isEmpty()) {

                        ventana.dispose();

                    } else {

                        aplicacion.salir(true);
                    }
                }
            });

            ventana.setVisible(true);
        });
    }
}
