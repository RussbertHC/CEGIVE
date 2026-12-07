import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class Main extends JFrame {

    private final RepositorioDatos repo = new RepositorioDatos();
    private final List<ItemRecibo> reciboActual = new ArrayList<>();

    // Pestaña Inventario
    private DefaultTableModel modeloInventario;
    private JTextField txtNuevoNombre;
    private JTextField txtNuevaDesc;
    private JTextField txtNuevoPrecio;
    private JTextField txtNuevoStock;
    private JCheckBox chkNuevaDisp;

    private JComboBox<ProductoItem> cbAumentarProd;
    private JTextField txtCantidadAumentar;

    // Pestaña Recibo
    private JComboBox<ProductoItem> cbReciboProd;
    private JLabel lblReciboPrecioUnit;
    private JLabel lblReciboStock;
    private JTextField txtReciboCant;
    private DefaultTableModel modeloRecibo;
    private JTable tablaRecibo;
    private JLabel lblTotalRecibo;
    private JTextArea txtHistorialRecibos;

    public Main() {
        setTitle("Sistema de Inventario y Recibos - MySQL");
        setSize(940, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        initUI();
        refrescarTodo();
        cargarHistorialRecibos();
    }

    private void initUI() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Inventario", crearPanelInventario());
        tabs.addTab("Recibo / Venta", crearPanelRecibo());
        add(tabs);
    }

    //  PESTAÑA 1: INVENTARIO
    private JPanel crearPanelInventario() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel topPanel = new JPanel(new GridLayout(1, 2, 10, 10));

        // Bloque A: Agregar producto nuevo
        JPanel panelNuevo = new JPanel(new GridLayout(6, 2, 6, 6));
        panelNuevo.setBorder(BorderFactory.createTitledBorder("Agregar producto nuevo"));

        txtNuevoNombre = new JTextField();
        txtNuevaDesc = new JTextField();
        txtNuevoPrecio = new JTextField("0.00");
        txtNuevoStock = new JTextField("10");
        chkNuevaDisp = new JCheckBox("Disponible", true);
        JButton btnCrearProd = new JButton("Guardar producto");

        panelNuevo.add(new JLabel("Nombre:"));
        panelNuevo.add(txtNuevoNombre);
        panelNuevo.add(new JLabel("Descripción:"));
        panelNuevo.add(txtNuevaDesc);
        panelNuevo.add(new JLabel("Precio unitario:"));
        panelNuevo.add(txtNuevoPrecio);
        panelNuevo.add(new JLabel("Stock inicial:"));
        panelNuevo.add(txtNuevoStock);
        panelNuevo.add(new JLabel("Estado:"));
        panelNuevo.add(chkNuevaDisp);
        panelNuevo.add(new JLabel(""));
        panelNuevo.add(btnCrearProd);

        // Bloque B: Aumentar inventario
        JPanel panelAumentar = new JPanel(new GridLayout(3, 2, 6, 6));
        panelAumentar.setBorder(BorderFactory.createTitledBorder("Aumentar inventario"));

        cbAumentarProd = new JComboBox<>();
        txtCantidadAumentar = new JTextField("5");
        JButton btnAumentar = new JButton("Aumentar stock");

        panelAumentar.add(new JLabel("Producto:"));
        panelAumentar.add(cbAumentarProd);
        panelAumentar.add(new JLabel("Cantidad a sumar:"));
        panelAumentar.add(txtCantidadAumentar);
        panelAumentar.add(new JLabel(""));
        panelAumentar.add(btnAumentar);

        topPanel.add(panelNuevo);
        topPanel.add(panelAumentar);
        panel.add(topPanel, BorderLayout.NORTH);

        // Tabla de inventario
        String[] colsInv = {
                "ID", "Nombre del producto", "Descripción",
                "Precio unitario", "Stock", "Disponible"
        };
        modeloInventario = new DefaultTableModel(colsInv, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tablaInv = new JTable(modeloInventario);
        panel.add(new JScrollPane(tablaInv), BorderLayout.CENTER);

        // Inferior
        JPanel bottomInv = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton btnToggleDisp = new JButton("Alternar disponibilidad (seleccionado)");
        JButton btnEliminarProd = new JButton("Quitar producto (seleccionado)");
        bottomInv.add(btnToggleDisp);
        bottomInv.add(btnEliminarProd);
        panel.add(bottomInv, BorderLayout.SOUTH);

        btnCrearProd.addActionListener(e -> crearProducto());
        btnAumentar.addActionListener(e -> aumentarInventario());
        btnToggleDisp.addActionListener(e -> alternarDisponibilidad(tablaInv));
        btnEliminarProd.addActionListener(e -> eliminarProducto(tablaInv));

        return panel;
    }

    // ==================== PESTAÑA 2: RECIBO ====================
    private JPanel crearPanelRecibo() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel topRecibo = new JPanel(new GridLayout(2, 4, 8, 8));
        topRecibo.setBorder(BorderFactory.createTitledBorder("Agregar al recibo (usa productos del inventario)"));

        cbReciboProd = new JComboBox<>();
        lblReciboPrecioUnit = new JLabel("$0.00");
        lblReciboStock = new JLabel("0");
        txtReciboCant = new JTextField("1");
        JButton btnAddRecibo = new JButton("Añadir al recibo");
        JButton btnQuitarItemRecibo = new JButton("Quitar fila del recibo");

        topRecibo.add(new JLabel("Producto:"));
        topRecibo.add(cbReciboProd);
        topRecibo.add(new JLabel("Precio unitario:"));
        topRecibo.add(lblReciboPrecioUnit);

        topRecibo.add(new JLabel("Stock actual / Cantidad:"));
        JPanel cantPanel = new JPanel(new GridLayout(1, 2, 4, 0));
        cantPanel.add(lblReciboStock);
        cantPanel.add(txtReciboCant);
        topRecibo.add(cantPanel);
        topRecibo.add(btnAddRecibo);
        topRecibo.add(btnQuitarItemRecibo);

        panel.add(topRecibo, BorderLayout.NORTH);

        String[] colsRecibo = {
                "ID Prod.", "Nombre del producto", "Descripción",
                "Disponible", "Precio unitario", "Cantidad", "Subtotal"
        };
        modeloRecibo = new DefaultTableModel(colsRecibo, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        tablaRecibo = new JTable(modeloRecibo);

        txtHistorialRecibos = new JTextArea(7, 40);
        txtHistorialRecibos.setEditable(false);
        txtHistorialRecibos.setBorder(BorderFactory.createTitledBorder("Recibos guardados en MySQL"));

        JSplitPane split = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(tablaRecibo),
                new JScrollPane(txtHistorialRecibos)
        );
        split.setResizeWeight(0.65);
        panel.add(split, BorderLayout.CENTER);

        JPanel bottomRecibo = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 6));
        lblTotalRecibo = new JLabel("Total Recibo: $0.00");
        lblTotalRecibo.setFont(lblTotalRecibo.getFont().deriveFont(Font.BOLD, 15f));

        JButton btnCancelarRecibo = new JButton("Vaciar recibo");
        JButton btnConcretarRecibo = new JButton("Concretar recibo y descontar stock");

        bottomRecibo.add(lblTotalRecibo);
        bottomRecibo.add(btnCancelarRecibo);
        bottomRecibo.add(btnConcretarRecibo);
        panel.add(bottomRecibo, BorderLayout.SOUTH);

        cbReciboProd.addActionListener(e -> actualizarPreviewRecibo());
        btnAddRecibo.addActionListener(e -> agregarAlRecibo());
        btnQuitarItemRecibo.addActionListener(e -> quitarDelRecibo());
        btnCancelarRecibo.addActionListener(e -> {
            reciboActual.clear();
            refrescarTablaRecibo();
        });
        btnConcretarRecibo.addActionListener(e -> concretarRecibo());

        return panel;
    }

    // interfaz
    private void crearProducto() {
        String nombre = txtNuevoNombre.getText().trim();
        String desc = txtNuevaDesc.getText().trim();
        if (nombre.isEmpty()) {
            msgError("El nombre del producto es obligatorio.");
            return;
        }
        try {
            BigDecimal precio = new BigDecimal(txtNuevoPrecio.getText().trim());
            int stock = Integer.parseInt(txtNuevoStock.getText().trim());
            if (precio.compareTo(BigDecimal.ZERO) < 0 || stock < 0) {
                msgError("Precio y stock no pueden ser negativos.");
                return;
            }
            boolean disp = chkNuevaDisp.isSelected() && stock > 0;
            repo.agregarProducto(nombre, desc, precio, stock, disp);
            txtNuevoNombre.setText("");
            txtNuevaDesc.setText("");
            txtNuevoPrecio.setText("0.00");
            txtNuevoStock.setText("10");
            refrescarTodo();
        } catch (NumberFormatException ex) {
            msgError("Revisa que precio y stock sean números válidos.");
        } catch (SQLException ex) {
            msgError("Error al guardar producto en MySQL: " + ex.getMessage());
        }
    }

    private void aumentarInventario() {
        ProductoItem item = (ProductoItem) cbAumentarProd.getSelectedItem();
        if (item == null) return;
        try {
            int suma = Integer.parseInt(txtCantidadAumentar.getText().trim());
            if (suma <= 0) {
                msgError("La cantidad a sumar debe ser mayor que 0.");
                return;
            }
            producto p = item.datos;
            p.setInventario(p.getInventario() + suma);
            if (p.getInventario() > 0) {
                p.setDisponibilidad(true);
            }
            repo.actualizarProducto(p);
            refrescarTodo();
        } catch (NumberFormatException ex) {
            msgError("Ingresa una cantidad entera válida.");
        } catch (SQLException ex) {
            msgError("Error al actualizar stock en MySQL: " + ex.getMessage());
        }
    }

    private void alternarDisponibilidad(JTable tabla) {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            msgError("Selecciona un producto en la tabla.");
            return;
        }
        int id = (int) modeloInventario.getValueAt(fila, 0);
        ProductoItem item = repo.buscarPorId(id);
        if (item != null) {
            producto p = item.datos;
            if (!p.isDisponibilidad() && p.getInventario() <= 0) {
                msgError("No puedes marcar como disponible un producto con stock 0.");
                return;
            }
            try {
                p.setDisponibilidad(!p.isDisponibilidad());
                repo.actualizarProducto(p);
                refrescarTodo();
            } catch (SQLException ex) {
                msgError("Error al cambiar disponibilidad en MySQL: " + ex.getMessage());
            }
        }
    }

    private void eliminarProducto(JTable tabla) {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            msgError("Selecciona un producto para quitar.");
            return;
        }
        int id = (int) modeloInventario.getValueAt(fila, 0);
        boolean enRecibo = reciboActual.stream().anyMatch(i -> i.item.datos.getId() == id);
        if (enRecibo) {
            msgError("Ese producto está en el recibo actual. Quítalo primero del recibo.");
            return;
        }
        try {
            repo.eliminarProducto(id);
            refrescarTodo();
        } catch (SQLException ex) {
            msgError("No se pudo eliminar en MySQL (puede estar en un recibo ya guardado): " + ex.getMessage());
        }
    }

    private void actualizarPreviewRecibo() {
        ProductoItem item = (ProductoItem) cbReciboProd.getSelectedItem();
        if (item == null) {
            lblReciboPrecioUnit.setText("$0.00");
            lblReciboStock.setText("0");
            return;
        }
        producto p = item.datos;
        lblReciboPrecioUnit.setText("$" + p.getPrecio().setScale(2, RoundingMode.HALF_UP));
        lblReciboStock.setText(p.getInventario() + (p.isDisponibilidad() ? " disp." : " (No disp.)"));
    }

    private void agregarAlRecibo() {
        ProductoItem item = (ProductoItem) cbReciboProd.getSelectedItem();
        if (item == null) return;
        producto p = item.datos;

        if (!p.isDisponibilidad() || p.getInventario() <= 0) {
            msgError("El producto no está disponible o no tiene stock.");
            return;
        }

        int cant;
        try {
            cant = Integer.parseInt(txtReciboCant.getText().trim());
        } catch (NumberFormatException ex) {
            msgError("Ingresa una cantidad entera válida.");
            return;
        }

        if (cant <= 0) {
            msgError("La cantidad debe ser mayor que 0.");
            return;
        }

        int yaEnRecibo = reciboActual.stream()
                .filter(i -> i.item.datos.getId() == p.getId())
                .mapToInt(i -> i.cantidad)
                .sum();

        if (yaEnRecibo + cant > p.getInventario()) {
            msgError("Supera el inventario disponible (" + p.getInventario() + " en stock, " + yaEnRecibo + " ya en el recibo).");
            return;
        }

        for (ItemRecibo ir : reciboActual) {
            if (ir.item.datos.getId() == p.getId()) {
                ir.cantidad += cant;
                refrescarTablaRecibo();
                return;
            }
        }

        reciboActual.add(new ItemRecibo(item, cant, p.getPrecio()));
        refrescarTablaRecibo();
    }

    private void quitarDelRecibo() {
        int fila = tablaRecibo.getSelectedRow();
        if (fila < 0) {
            msgError("Selecciona una fila del recibo para quitar.");
            return;
        }
        reciboActual.remove(fila);
        refrescarTablaRecibo();
    }

    private void concretarRecibo() {
        if (reciboActual.isEmpty()) {
            msgError("El recibo está vacío.");
            return;
        }

        for (ItemRecibo ir : reciboActual) {
            producto p = ir.item.datos;
            if (!p.isDisponibilidad() || ir.cantidad > p.getInventario()) {
                msgError("Stock insuficiente o producto no disponible para: " + p.getNombre());
                return;
            }
        }

        try {
            int reciboId = repo.concretarReciboEnMySQL(reciboActual);
            reciboActual.clear();
            refrescarTodo();
            cargarHistorialRecibos();
            JOptionPane.showMessageDialog(this, "Recibo #" + reciboId + " guardado en MySQL y stock descontado.");
        } catch (SQLException ex) {
            msgError("Error al concretar recibo en MySQL (se revirtieron cambios): " + ex.getMessage());
        }
    }

    private void refrescarTodo() {
        modeloInventario.setRowCount(0);
        ProductoItem selAum = (ProductoItem) cbAumentarProd.getSelectedItem();
        ProductoItem selRec = (ProductoItem) cbReciboProd.getSelectedItem();

        cbAumentarProd.removeAllItems();
        cbReciboProd.removeAllItems();

        try {
            for (ProductoItem item : repo.listarProductos()) {
                producto p = item.datos;
                modeloInventario.addRow(new Object[]{
                        p.getId(),
                        p.getNombre(),
                        item.descripcion,
                        "$" + p.getPrecio().setScale(2, RoundingMode.HALF_UP),
                        p.getInventario(),
                        p.isDisponibilidad() ? "Sí" : "No"
                });
                cbAumentarProd.addItem(item);
                cbReciboProd.addItem(item);
            }
        } catch (SQLException ex) {
            msgError("Error al cargar productos desde MySQL: " + ex.getMessage());
        }

        if (selAum != null) cbAumentarProd.setSelectedItem(selAum);
        if (selRec != null) cbReciboProd.setSelectedItem(selRec);

        actualizarPreviewRecibo();
        refrescarTablaRecibo();
    }

    private void refrescarTablaRecibo() {
        modeloRecibo.setRowCount(0);
        BigDecimal total = BigDecimal.ZERO;
        for (ItemRecibo ir : reciboActual) {
            producto p = ir.item.datos;
            BigDecimal sub = ir.precioUnitario.multiply(BigDecimal.valueOf(ir.cantidad));
            total = total.add(sub);
            modeloRecibo.addRow(new Object[]{
                    p.getId(),
                    p.getNombre(),
                    ir.item.descripcion,
                    p.isDisponibilidad() ? "Sí" : "No",
                    "$" + ir.precioUnitario.setScale(2, RoundingMode.HALF_UP),
                    ir.cantidad,
                    "$" + sub.setScale(2, RoundingMode.HALF_UP)
            });
        }
        lblTotalRecibo.setText("Total Recibo: $" + total.setScale(2, RoundingMode.HALF_UP));
    }

    private void cargarHistorialRecibos() {
        try {
            txtHistorialRecibos.setText(repo.obtenerHistorialRecibos());
        } catch (SQLException ex) {
            txtHistorialRecibos.setText("No se pudo cargar historial: " + ex.getMessage());
        }
    }

    private void msgError(String m) {
        JOptionPane.showMessageDialog(this, m, "Aviso", JOptionPane.WARNING_MESSAGE);
    }

    // SQL  modificaciones
    static class ProductoItem {
        final producto datos;
        final String descripcion;

        ProductoItem(producto datos, String descripcion) {
            this.datos = datos;
            this.descripcion = descripcion == null ? "" : descripcion;
        }

        @Override
        public String toString() {
            return datos.getId() + " - " + datos.getNombre();
        }
    }

    static class ItemRecibo {
        final ProductoItem item;
        int cantidad;
        final BigDecimal precioUnitario;

        ItemRecibo(ProductoItem item, int cantidad, BigDecimal precioUnitario) {
            this.item = item;
            this.cantidad = cantidad;
            this.precioUnitario = precioUnitario;
        }
    }

    static final class RepositorioDatos {
        private final Map<Integer, ProductoItem> cacheProductos = new HashMap<>();

        List<ProductoItem> listarProductos() throws SQLException {
            List<ProductoItem> lista = new ArrayList<>();
            cacheProductos.clear();

            String sql = "SELECT id, nombre, descripcion, precio_unitario, stock, disponible FROM productos ORDER BY id";
            try (Connection conn = ConexionMySQL.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    producto p = new producto(
                            rs.getInt("id"),
                            rs.getString("nombre"),
                            rs.getBigDecimal("precio_unitario"),
                            rs.getInt("stock"),
                            rs.getBoolean("disponible")
                    );
                    ProductoItem item = new ProductoItem(p, rs.getString("descripcion"));
                    lista.add(item);
                    cacheProductos.put(p.getId(), item);
                }
            }
            return lista;
        }

        ProductoItem buscarPorId(int id) {
            return cacheProductos.get(id);
        }

        void agregarProducto(String nombre, String desc, BigDecimal precio, int stock, boolean disp) throws SQLException {
            String sql = "INSERT INTO productos (nombre, descripcion, precio_unitario, stock, disponible) VALUES (?, ?, ?, ?, ?)";
            try (Connection conn = ConexionMySQL.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, nombre);
                ps.setString(2, desc);
                ps.setBigDecimal(3, precio);
                ps.setInt(4, stock);
                ps.setBoolean(5, disp);
                ps.executeUpdate();
            }
        }

        void actualizarProducto(producto p) throws SQLException {
            String sql = "UPDATE productos SET nombre = ?, precio_unitario = ?, stock = ?, disponible = ? WHERE id = ?";
            try (Connection conn = ConexionMySQL.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, p.getNombre());
                ps.setBigDecimal(2, p.getPrecio());
                ps.setInt(3, p.getInventario());
                ps.setBoolean(4, p.isDisponibilidad());
                ps.setInt(5, p.getId());
                ps.executeUpdate();
            }
        }

        void eliminarProducto(int id) throws SQLException {
            String sql = "DELETE FROM productos WHERE id = ?";
            try (Connection conn = ConexionMySQL.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        }

        int concretarReciboEnMySQL(List<ItemRecibo> items) throws SQLException {
            BigDecimal total = BigDecimal.ZERO;
            for (ItemRecibo ir : items) {
                total = total.add(ir.precioUnitario.multiply(BigDecimal.valueOf(ir.cantidad)));
            }

            String insertRecibo = "INSERT INTO recibos (total) VALUES (?)";
            String insertDetalle = "INSERT INTO recibo_detalle (recibo_id, producto_id, cantidad, precio_unitario, subtotal) VALUES (?, ?, ?, ?, ?)";
            String updateStock = "UPDATE productos SET stock = stock - ?, disponible = CASE WHEN (stock - ?) <= 0 THEN FALSE ELSE disponible END WHERE id = ? AND stock >= ?";

            try (Connection conn = ConexionMySQL.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    int reciboId;
                    try (PreparedStatement psRec = conn.prepareStatement(insertRecibo, Statement.RETURN_GENERATED_KEYS)) {
                        psRec.setBigDecimal(1, total);
                        psRec.executeUpdate();
                        try (ResultSet keys = psRec.getGeneratedKeys()) {
                            if (!keys.next()) {
                                throw new SQLException("No se pudo obtener el ID del recibo.");
                            }
                            reciboId = keys.getInt(1);
                        }
                    }

                    try (PreparedStatement psDet = conn.prepareStatement(insertDetalle);
                         PreparedStatement psStock = conn.prepareStatement(updateStock)) {

                        for (ItemRecibo ir : items) {
                            int prodId = ir.item.datos.getId();
                            BigDecimal sub = ir.precioUnitario.multiply(BigDecimal.valueOf(ir.cantidad));

                            psStock.setInt(1, ir.cantidad);
                            psStock.setInt(2, ir.cantidad);
                            psStock.setInt(3, prodId);
                            psStock.setInt(4, ir.cantidad);
                            int filas = psStock.executeUpdate();
                            if (filas == 0) {
                                throw new SQLException("Stock insuficiente al confirmar: " + ir.item.datos.getNombre());
                            }

                            psDet.setInt(1, reciboId);
                            psDet.setInt(2, prodId);
                            psDet.setInt(3, ir.cantidad);
                            psDet.setBigDecimal(4, ir.precioUnitario);
                            psDet.setBigDecimal(5, sub);
                            psDet.executeUpdate();
                        }
                    }

                    conn.commit();
                    return reciboId;
                } catch (SQLException ex) {
                    conn.rollback();
                    throw ex;
                } finally {
                    conn.setAutoCommit(true);
                }
            }
        }

        String obtenerHistorialRecibos() throws SQLException {
            StringBuilder sb = new StringBuilder();
            String sql = """
                    SELECT r.id AS recibo_id, r.fecha_creacion, r.total,
                           p.nombre, d.cantidad, d.precio_unitario, d.subtotal
                    FROM recibos r
                    JOIN recibo_detalle d ON d.recibo_id = r.id
                    JOIN productos p ON p.id = d.producto_id
                    ORDER BY r.id DESC, d.id ASC
                    """;

            try (Connection conn = ConexionMySQL.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                int ultimoRecibo = -1;
                while (rs.next()) {
                    int rid = rs.getInt("recibo_id");
                    if (rid != ultimoRecibo) {
                        if (ultimoRecibo != -1) sb.append("\n");
                        sb.append("=== RECIBO #").append(rid)
                          .append(" | ").append(rs.getTimestamp("fecha_creacion"))
                          .append(" | Total: $").append(rs.getBigDecimal("total").setScale(2, RoundingMode.HALF_UP))
                          .append(" ===\n");
                        ultimoRecibo = rid;
                    }
                    sb.append("• ").append(rs.getString("nombre"))
                      .append(" x").append(rs.getInt("cantidad"))
                      .append(" @ $").append(rs.getBigDecimal("precio_unitario").setScale(2, RoundingMode.HALF_UP))
                      .append(" = $").append(rs.getBigDecimal("subtotal").setScale(2, RoundingMode.HALF_UP))
                      .append("\n");
                }
            }
            return sb.length() == 0 ? "Aún no hay recibos concretados en la base de datos." : sb.toString();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().setVisible(true));
    }
}