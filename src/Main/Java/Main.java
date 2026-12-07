import java.awt.*;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class Main extends JFrame {

    private static final Color AZUL_HEADER = new Color(28, 56, 86);
    private static final Color VERDE_BTN = new Color(34, 150, 72);
    private static final Color AZUL_BTN = new Color(22, 102, 186);

    private final RepositorioLocal repo = new RepositorioLocal();
    private final List<ItemCarrito> carrito = new ArrayList<>();

    // Pestaña 1: Catálogo e Inventario
    private DefaultTableModel modeloCatalogo;
    private JTable tablaCatalogo;

    // Pestaña 2: Nueva Venta
    private JComboBox<ProductoDato> cbVentaProducto;
    private JTextField txtVentaCantidad;
    private DefaultTableModel modeloCarrito;
    private JTable tablaCarrito;
    private JLabel lblTotalVenta;

    // Pestaña 3: Historial de Ventas
    private DefaultTableModel modeloHistorial;
    private JTextArea txtDetalleRecibo;

    public Main() {
        setTitle("CEGIVE - Control de Catálogo y Ventas");
        setSize(980, 620);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        initUI();
        refrescarCatalogo();
        refrescarCarrito();
        refrescarHistorial();
    }

    private void initUI() {
        setLayout(new BorderLayout());

        // Encabezado estilo CEGIVE
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(AZUL_HEADER);
        header.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));

        JLabel lblTitulo = new JLabel("CEGIVE");
        lblTitulo.setForeground(Color.WHITE);
        lblTitulo.setFont(new Font("SansSerif", Font.BOLD, 20));

        JLabel lblSubtitulo = new JLabel("Control de Catálogo y Ventas");
        lblSubtitulo.setForeground(new Color(210, 224, 240));
        lblSubtitulo.setFont(new Font("SansSerif", Font.PLAIN, 13));

        header.add(lblTitulo, BorderLayout.WEST);
        header.add(lblSubtitulo, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // 3 pestañas (sin Proyección de Ingresos)
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("SansSerif", Font.BOLD, 12));
        tabs.addTab("1. Catálogo e Inventario", crearPanelCatalogo());
        tabs.addTab("2. Nueva Venta", crearPanelNuevaVenta());
        tabs.addTab("3. Historial de Ventas", crearPanelHistorial());

        add(tabs, BorderLayout.CENTER);
    }

    // ==================== 1. CATÁLOGO E INVENTARIO ====================
    private JPanel crearPanelCatalogo() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel barraAcciones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));

        JButton btnRegistrar = new JButton("+ Registrar Nuevo Producto");
        btnRegistrar.setBackground(VERDE_BTN);
        btnRegistrar.setForeground(Color.WHITE);
        btnRegistrar.setFocusPainted(false);

        JButton btnReabastecer = new JButton("+ Reabastecer Stock");
        btnReabastecer.setBackground(AZUL_BTN);
        btnReabastecer.setForeground(Color.WHITE);
        btnReabastecer.setFocusPainted(false);

        JButton btnActualizar = new JButton("Actualizar Lista");
        btnActualizar.setBackground(Color.WHITE);
        btnActualizar.setFocusPainted(false);

        barraAcciones.add(btnRegistrar);
        barraAcciones.add(btnReabastecer);
        barraAcciones.add(btnActualizar);
        panel.add(barraAcciones, BorderLayout.NORTH);

        String[] columnas = {"ID", "Producto", "Precio Unitario", "Stock Disponible"};
        modeloCatalogo = new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tablaCatalogo = new JTable(modeloCatalogo);
        tablaCatalogo.setRowHeight(24);
        panel.add(new JScrollPane(tablaCatalogo), BorderLayout.CENTER);

        btnRegistrar.addActionListener(e -> dialogoRegistrarProducto());
        btnReabastecer.addActionListener(e -> dialogoReabastecerStock());
        btnActualizar.addActionListener(e -> refrescarCatalogo());

        return panel;
    }

    private void dialogoRegistrarProducto() {
        JTextField txtNombre = new JTextField();
        JTextField txtPrecio = new JTextField("0.00");
        JTextField txtStock = new JTextField("1");

        JPanel form = new JPanel(new GridLayout(3, 2, 8, 8));
        form.add(new JLabel("Nombre del producto:"));
        form.add(txtNombre);
        form.add(new JLabel("Precio unitario (S/):"));
        form.add(txtPrecio);
        form.add(new JLabel("Stock inicial:"));
        form.add(txtStock);

        int res = JOptionPane.showConfirmDialog(
                this, form, "Registrar Nuevo Producto",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE
        );
        if (res != JOptionPane.OK_OPTION) return;

        String nombre = txtNombre.getText().trim();
        if (nombre.isEmpty()) {
            aviso("El nombre del producto es obligatorio.");
            return;
        }

        try {
            BigDecimal precio = new BigDecimal(txtPrecio.getText().trim()).setScale(2, RoundingMode.HALF_UP);
            int stock = Integer.parseInt(txtStock.getText().trim());
            if (precio.compareTo(BigDecimal.ZERO) < 0 || stock < 0) {
                aviso("El precio y el stock no pueden ser negativos.");
                return;
            }

            ProductoDato creado = repo.crearProducto(nombre, precio, stock);
            refrescarCatalogo();
            JOptionPane.showMessageDialog(
                    this,
                    "Producto registrado con ID #" + creado.id,
                    "Mensaje",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (NumberFormatException ex) {
            aviso("Ingresa un precio válido y un stock entero válido.");
        }
    }

    private void dialogoReabastecerStock() {
        JTextField txtId = new JTextField();
        int filaSel = tablaCatalogo.getSelectedRow();
        if (filaSel >= 0) {
            txtId.setText(String.valueOf(modeloCatalogo.getValueAt(filaSel, 0)));
        }
        JTextField txtCantidad = new JTextField("1");

        JPanel form = new JPanel(new GridLayout(2, 2, 8, 8));
        form.add(new JLabel("ID del producto:"));
        form.add(txtId);
        form.add(new JLabel("Cantidad de unidades que ingresan:"));
        form.add(txtCantidad);

        int res = JOptionPane.showConfirmDialog(
                this, form, "Reabastecer Stock",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE
        );
        if (res != JOptionPane.OK_OPTION) return;

        try {
            int id = Integer.parseInt(txtId.getText().trim());
            int suma = Integer.parseInt(txtCantidad.getText().trim());
            if (suma <= 0) {
                aviso("La cantidad que ingresa debe ser mayor que 0.");
                return;
            }

            ProductoDato prod = repo.buscarPorId(id);
            if (prod == null) {
                aviso("No existe un producto con el ID #" + id + ".");
                return;
            }

            prod.stock += suma;
            prod.disponible = prod.stock > 0;
            repo.guardarProductos();
            refrescarCatalogo();
            JOptionPane.showMessageDialog(
                    this,
                    "Stock actualizado para \"" + prod.nombre + "\". Stock actual: " + prod.stock,
                    "Mensaje",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (NumberFormatException ex) {
            aviso("Ingresa un ID y una cantidad entera válidos.");
        }
    }

    // ==================== 2. NUEVA VENTA ====================
    private JPanel crearPanelNuevaVenta() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel barraVenta = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        cbVentaProducto = new JComboBox<>();
        cbVentaProducto.setPreferredSize(new Dimension(430, 28));

        txtVentaCantidad = new JTextField("1", 6);

        JButton btnAgregarCarrito = new JButton("Agregar al Carrito");
        btnAgregarCarrito.setBackground(AZUL_BTN);
        btnAgregarCarrito.setForeground(Color.WHITE);
        btnAgregarCarrito.setFocusPainted(false);

        JButton btnQuitarFila = new JButton("Quitar Seleccionado");

        barraVenta.add(new JLabel("Producto:"));
        barraVenta.add(cbVentaProducto);
        barraVenta.add(new JLabel("Cantidad:"));
        barraVenta.add(txtVentaCantidad);
        barraVenta.add(btnAgregarCarrito);
        barraVenta.add(btnQuitarFila);
        panel.add(barraVenta, BorderLayout.NORTH);

        String[] colsCarrito = {"ID Prod.", "Producto", "Cantidad", "Precio Unit.", "Subtotal"};
        modeloCarrito = new DefaultTableModel(colsCarrito, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tablaCarrito = new JTable(modeloCarrito);
        tablaCarrito.setRowHeight(24);
        panel.add(new JScrollPane(tablaCarrito), BorderLayout.CENTER);

        JPanel pieVenta = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 6));
        lblTotalVenta = new JLabel("Total: S/ 0.00");
        lblTotalVenta.setFont(new Font("SansSerif", Font.BOLD, 15));

        JButton btnLimpiar = new JButton("Vaciar Carrito");
        JButton btnConcretarVenta = new JButton("Concretar Recibo / Venta");
        btnConcretarVenta.setBackground(VERDE_BTN);
        btnConcretarVenta.setForeground(Color.WHITE);
        btnConcretarVenta.setFocusPainted(false);

        pieVenta.add(lblTotalVenta);
        pieVenta.add(btnLimpiar);
        pieVenta.add(btnConcretarVenta);
        panel.add(pieVenta, BorderLayout.SOUTH);

        btnAgregarCarrito.addActionListener(e -> agregarAlCarrito());
        btnQuitarFila.addActionListener(e -> quitarDelCarrito());
        btnLimpiar.addActionListener(e -> {
            carrito.clear();
            refrescarCarrito();
        });
        btnConcretarVenta.addActionListener(e -> concretarVenta());

        return panel;
    }

    private void agregarAlCarrito() {
        ProductoDato prod = (ProductoDato) cbVentaProducto.getSelectedItem();
        if (prod == null) {
            aviso("No hay productos en el catálogo.");
            return;
        }

        int cant;
        try {
            cant = Integer.parseInt(txtVentaCantidad.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Cantidad inválida o supera el stock disponible (" + prod.stock + " und.).",
                    "Stock insuficiente",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        if (cant <= 0 || prod.stock <= 0) {
            JOptionPane.showMessageDialog(
                    this,
                    "Cantidad inválida o supera el stock disponible (" + prod.stock + " und.).",
                    "Stock insuficiente",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        int yaEnCarrito = 0;
        for (ItemCarrito ic : carrito) {
            if (ic.producto.id == prod.id) {
                yaEnCarrito += ic.cantidad;
            }
        }

        if (yaEnCarrito + cant > prod.stock) {
            JOptionPane.showMessageDialog(
                    this,
                    "Cantidad inválida o supera el stock disponible (" + prod.stock + " und.).",
                    "Stock insuficiente",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        carrito.add(new ItemCarrito(prod, cant, prod.precioUnitario));
        refrescarCarrito();
    }

    private void quitarDelCarrito() {
        int fila = tablaCarrito.getSelectedRow();
        if (fila < 0) {
            aviso("Selecciona una fila del carrito para quitar.");
            return;
        }
        carrito.remove(fila);
        refrescarCarrito();
    }

    private void concretarVenta() {
        if (carrito.isEmpty()) {
            aviso("Agrega al menos un producto al carrito antes de concretar la venta.");
            return;
        }

        // Verificar stock actual antes de descontar
        for (ItemCarrito ic : carrito) {
            ProductoDato actual = repo.buscarPorId(ic.producto.id);
            if (actual == null || actual.stock < ic.cantidad) {
                JOptionPane.showMessageDialog(
                        this,
                        "Cantidad inválida o supera el stock disponible (" + (actual == null ? 0 : actual.stock) + " und.).",
                        "Stock insuficiente",
                        JOptionPane.WARNING_MESSAGE
                );
                refrescarCatalogo();
                return;
            }
        }

        BigDecimal totalCobrado = BigDecimal.ZERO;
        List<String> lineasDetalle = new ArrayList<>();

        for (ItemCarrito ic : carrito) {
            ProductoDato actual = repo.buscarPorId(ic.producto.id);
            actual.stock -= ic.cantidad;
            actual.disponible = actual.stock > 0;

            BigDecimal subtotal = ic.precioUnitario.multiply(BigDecimal.valueOf(ic.cantidad)).setScale(2, RoundingMode.HALF_UP);
            totalCobrado = totalCobrado.add(subtotal);

            // Instancia de desc_venta si existe la clase en el proyecto
            crearInstanciaDescVenta(actual.id, ic.cantidad, ic.precioUnitario);

            lineasDetalle.add(
                    "#" + actual.id + " - " + actual.nombre
                            + " | Cant: " + ic.cantidad
                            + " | P.Unit: " + formatoSoles(ic.precioUnitario)
                            + " | Subtotal: " + formatoSoles(subtotal)
            );
        }

        totalCobrado = totalCobrado.setScale(2, RoundingMode.HALF_UP);
        int numeroVenta = repo.registrarVenta(totalCobrado, lineasDetalle);
        repo.guardarProductos();

        carrito.clear();
        refrescarCatalogo();
        refrescarCarrito();
        refrescarHistorial();

        JOptionPane.showMessageDialog(
                this,
                "VENTA #" + numeroVenta + " REGISTRADA CON ÉXITO\nTotal cobrado: " + formatoSoles(totalCobrado),
                "Mensaje",
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    // ==================== 3. HISTORIAL DE VENTAS ====================
    private JPanel crearPanelHistorial() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        JButton btnRefrescarHist = new JButton("Actualizar Historial");
        top.add(btnRefrescarHist);
        panel.add(top, BorderLayout.NORTH);

        String[] colsHist = {"Recibo #", "Fecha y Hora", "Ítems", "Total Cobrado"};
        modeloHistorial = new DefaultTableModel(colsHist, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tablaHistorial = new JTable(modeloHistorial);
        tablaHistorial.setRowHeight(24);

        txtDetalleRecibo = new JTextArea(8, 40);
        txtDetalleRecibo.setEditable(false);
        txtDetalleRecibo.setFont(new Font("Monospaced", Font.PLAIN, 12));
        txtDetalleRecibo.setBorder(BorderFactory.createTitledBorder("Detalle del recibo seleccionado"));

        JSplitPane split = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(tablaHistorial),
                new JScrollPane(txtDetalleRecibo)
        );
        split.setResizeWeight(0.55);
        panel.add(split, BorderLayout.CENTER);

        tablaHistorial.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int fila = tablaHistorial.getSelectedRow();
                if (fila >= 0 && fila < repo.ventas.size()) {
                    VentaRegistro vr = repo.ventas.get(fila);
                    txtDetalleRecibo.setText(vr.formatearRecibo());
                }
            }
        });

        btnRefrescarHist.addActionListener(e -> refrescarHistorial());

        return panel;
    }

    // ==================== REFRESCO DE VISTAS ====================
    private void refrescarCatalogo() {
        ProductoDato seleccionadoAntes = (ProductoDato) cbVentaProducto.getSelectedItem();

        modeloCatalogo.setRowCount(0);
        cbVentaProducto.removeAllItems();

        for (ProductoDato p : repo.productos) {
            modeloCatalogo.addRow(new Object[]{
                    p.id,
                    p.nombre,
                    formatoSoles(p.precioUnitario),
                    p.stock
            });
            cbVentaProducto.addItem(p);
        }

        if (seleccionadoAntes != null) {
            for (int i = 0; i < cbVentaProducto.getItemCount(); i++) {
                if (cbVentaProducto.getItemAt(i).id == seleccionadoAntes.id) {
                    cbVentaProducto.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    private void refrescarCarrito() {
        modeloCarrito.setRowCount(0);
        BigDecimal total = BigDecimal.ZERO;

        for (ItemCarrito ic : carrito) {
            BigDecimal sub = ic.precioUnitario.multiply(BigDecimal.valueOf(ic.cantidad)).setScale(2, RoundingMode.HALF_UP);
            total = total.add(sub);
            modeloCarrito.addRow(new Object[]{
                    ic.producto.id,
                    ic.producto.nombre,
                    ic.cantidad,
                    formatoSoles(ic.precioUnitario),
                    formatoSoles(sub)
            });
        }

        lblTotalVenta.setText("Total: " + formatoSoles(total.setScale(2, RoundingMode.HALF_UP)));
    }

    private void refrescarHistorial() {
        modeloHistorial.setRowCount(0);
        for (VentaRegistro vr : repo.ventas) {
            modeloHistorial.addRow(new Object[]{
                    "#" + vr.numeroVenta,
                    vr.fechaHora,
                    vr.detalles.size(),
                    formatoSoles(vr.total)
            });
        }
        if (repo.ventas.isEmpty()) {
            txtDetalleRecibo.setText("Aún no hay recibos concretados.");
        } else if (txtDetalleRecibo.getText().isBlank() || txtDetalleRecibo.getText().startsWith("Aún no hay")) {
            txtDetalleRecibo.setText(repo.ventas.get(0).formatearRecibo());
        }
    }

    private String formatoSoles(BigDecimal monto) {
        return "S/ " + monto.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private void aviso(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Aviso", JOptionPane.WARNING_MESSAGE);
    }

    // Puente opcional hacia tu clase desc_venta si está en el proyecto
    private static void crearInstanciaDescVenta(int productoId, int cantidad, BigDecimal precioUnitario) {
        try {
            Class<?> cls = Class.forName("desc_venta");
            Constructor<?> ctor = cls.getConstructor(int.class, int.class, BigDecimal.class);
            Object instancia = ctor.newInstance(productoId, cantidad, precioUnitario);
            Method mSub = cls.getMethod("getSubtotal");
            mSub.invoke(instancia);
        } catch (Exception ignored) {
            // Si se compila solo Main.java, no interrumpe la ejecución
        }
    }

    // ==================== MODELOS Y PERSISTENCIA LOCAL ====================
    static class ProductoDato {
        final int id;
        String nombre;
        BigDecimal precioUnitario;
        int stock;
        boolean disponible;

        ProductoDato(int id, String nombre, BigDecimal precioUnitario, int stock, boolean disponible) {
            this.id = id;
            this.nombre = nombre;
            this.precioUnitario = precioUnitario.setScale(2, RoundingMode.HALF_UP);
            this.stock = stock;
            this.disponible = disponible;
        }

        @Override
        public String toString() {
            return "#" + id + " - " + nombre + " (S/ " + precioUnitario.setScale(2, RoundingMode.HALF_UP) + " | Stock: " + stock + ")";
        }
    }

    static class ItemCarrito {
        final ProductoDato producto;
        final int cantidad;
        final BigDecimal precioUnitario;

        ItemCarrito(ProductoDato producto, int cantidad, BigDecimal precioUnitario) {
            this.producto = producto;
            this.cantidad = cantidad;
            this.precioUnitario = precioUnitario.setScale(2, RoundingMode.HALF_UP);
        }
    }

    static class VentaRegistro {
        final int numeroVenta;
        final String fechaHora;
        final BigDecimal total;
        final List<String> detalles;

        VentaRegistro(int numeroVenta, String fechaHora, BigDecimal total, List<String> detalles) {
            this.numeroVenta = numeroVenta;
            this.fechaHora = fechaHora;
            this.total = total.setScale(2, RoundingMode.HALF_UP);
            this.detalles = detalles;
        }

        String formatearRecibo() {
            StringBuilder sb = new StringBuilder();
            sb.append("RECIBO / VENTA #").append(numeroVenta).append("  |  ").append(fechaHora).append("\n");
            sb.append("------------------------------------------------------------\n");
            for (String d : detalles) {
                sb.append("• ").append(d).append("\n");
            }
            sb.append("------------------------------------------------------------\n");
            sb.append("TOTAL COBRADO: S/ ").append(total.setScale(2, RoundingMode.HALF_UP)).append("\n");
            return sb.toString();
        }
    }

    static final class RepositorioLocal {
        private final Path archivoProductos = Paths.get("cegive_productos.txt");
        private final Path archivoVentas = Paths.get("cegive_ventas.txt");
        private final List<ProductoDato> productos = new ArrayList<>();
        private final List<VentaRegistro> ventas = new ArrayList<>();
        private int nextId = 1;
        private int nextVentaId = 1;

        RepositorioLocal() {
            cargarProductos();
            cargarVentas();
        }

        private void cargarProductos() {
            if (!Files.exists(archivoProductos)) {
                crearProducto("Laptop HP", new BigDecimal("2500.00"), 5);
                crearProducto("Mouse Inalámbrico", new BigDecimal("45.00"), 2);
                crearProducto("iPhone 18 Pro Max de 1Tb", new BigDecimal("180.00"), 8);
                return;
            }

            try {
                int maxId = 0;
                for (String linea : Files.readAllLines(archivoProductos, StandardCharsets.UTF_8)) {
                    if (linea.isBlank()) continue;
                    String[] p = linea.split("\\|", -1);
                    if (p.length < 5) continue;
                    int id = Integer.parseInt(p[0]);
                    String nombre = p[1];
                    BigDecimal precio = new BigDecimal(p[2]);
                    int stock = Integer.parseInt(p[3]);
                    boolean disp = Boolean.parseBoolean(p[4]);
                    productos.add(new ProductoDato(id, nombre, precio, stock, disp));
                    if (id > maxId) maxId = id;
                }
                nextId = maxId + 1;
            } catch (IOException | NumberFormatException ignored) {
            }
        }

        private void cargarVentas() {
            if (!Files.exists(archivoVentas)) return;

            try {
                int maxVenta = 0;
                for (String linea : Files.readAllLines(archivoVentas, StandardCharsets.UTF_8)) {
                    if (linea.isBlank()) continue;
                    String[] p = linea.split("\\|", -1);
                    if (p.length < 4) continue;
                    int num = Integer.parseInt(p[0]);
                    String fecha = p[1];
                    BigDecimal total = new BigDecimal(p[2]);
                    List<String> items = new ArrayList<>();
                    if (!p[3].isBlank()) {
                        for (String item : p[3].split(";;")) {
                            items.add(item);
                        }
                    }
                    ventas.add(new VentaRegistro(num, fecha, total, items));
                    if (num > maxVenta) maxVenta = num;
                }
                nextVentaId = maxVenta + 1;
            } catch (IOException | NumberFormatException ignored) {
            }
        }

        ProductoDato crearProducto(String nombre, BigDecimal precio, int stock) {
            ProductoDato prod = new ProductoDato(nextId++, nombre.replace("|", "/"), precio, stock, stock > 0);
            productos.add(prod);
            guardarProductos();
            return prod;
        }

        ProductoDato buscarPorId(int id) {
            for (ProductoDato p : productos) {
                if (p.id == id) return p;
            }
            return null;
        }

        void guardarProductos() {
            List<String> lineas = new ArrayList<>();
            for (ProductoDato p : productos) {
                lineas.add(p.id + "|" + p.nombre.replace("|", "/") + "|" + p.precioUnitario.setScale(2, RoundingMode.HALF_UP) + "|" + p.stock + "|" + p.disponible);
            }
            try {
                Files.write(archivoProductos, lineas, StandardCharsets.UTF_8);
            } catch (IOException ignored) {
            }
        }

        int registrarVenta(BigDecimal total, List<String> detalles) {
            int num = nextVentaId++;
            String fecha = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
            VentaRegistro vr = new VentaRegistro(num, fecha, total, new ArrayList<>(detalles));
            ventas.add(vr);

            String unidos = String.join(";;", detalles).replace("|", "/");
            String linea = num + "|" + fecha + "|" + total.setScale(2, RoundingMode.HALF_UP) + "|" + unidos + System.lineSeparator();
            try {
                Files.writeString(archivoVentas, linea, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException ignored) {
            }
            return num;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().setVisible(true));
    }
}