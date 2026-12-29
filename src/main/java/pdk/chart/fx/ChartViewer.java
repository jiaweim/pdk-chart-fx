package pdk.chart.fx;

import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import pdk.chart.Chart;
import pdk.chart.fx.interaction.ChartMouseListenerFX;
import pdk.chart.fx.interaction.ZoomHandlerFX;
import pdk.chart.model.ChartRenderingInfo;
import pdk.chart.swing.ChartMouseEvent;
import pdk.chart.util.Args;
import pdk.chart.util.ExportUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Objects;

/**
 * A control for displaying a {@link pdk.chart.Chart} in JavaFX (embeds a
 * {@link ChartCanvas}, adds drag zooming and provides a popup menu for export
 * to PNG/JPG/SVG and PDF formats).  Many behaviours (tooltips, zooming etc) are
 * provided directly by the canvas.
 * <p>
 * As of this revision, each export action prompts the user for the output
 * dimensions (mirroring the behaviour of the Swing {@code ChartPanel}), and
 * the PNG export additionally supports a pixel scale factor for high-DPI
 * output.
 */
public class ChartViewer extends Region {

    private ChartCanvas canvas;

    /**
     * The zoom rectangle is used to display the zooming region when
     * doing a drag-zoom with the mouse.  Most of the time this rectangle
     * is not visible.
     */
    private Rectangle zoomRectangle;

    /**
     * The context menu for the chart viewer.
     */
    private ContextMenu contextMenu;

    /**
     * Creates a new instance, initially with no chart to display.  This
     * constructor is required so that this control can be used within
     * FXML.
     */
    public ChartViewer() {
        this(null);
    }

    /**
     * Creates a new viewer to display the supplied chart in JavaFX.
     *
     * @param chart the chart ({@code null} permitted).
     */
    public ChartViewer(Chart chart) {
        this(chart, true);
    }

    /**
     * Creates a new viewer instance.
     *
     * @param chart              the chart ({@code null} permitted).
     * @param contextMenuEnabled enable the context menu?
     */
    public ChartViewer(Chart chart, boolean contextMenuEnabled) {
        this.canvas = new ChartCanvas(chart);
        this.canvas.setTooltipEnabled(true);
        this.canvas.addMouseHandler(new ZoomHandlerFX("zoom", this));
        setFocusTraversable(true);
        getChildren().add(this.canvas);

        this.zoomRectangle = new Rectangle(0, 0, new Color(0, 0, 1, 0.25));
        this.zoomRectangle.setManaged(false);
        this.zoomRectangle.setVisible(false);
        getChildren().add(this.zoomRectangle);

        this.contextMenu = createContextMenu();
        setOnContextMenuRequested((ContextMenuEvent event) -> contextMenu.show(ChartViewer.this.getScene().getWindow(),
                event.getScreenX(), event.getScreenY()));
        this.contextMenu.setOnShowing(
                e -> ChartViewer.this.getCanvas().setTooltipEnabled(false));
        this.contextMenu.setOnHiding(
                e -> ChartViewer.this.getCanvas().setTooltipEnabled(true));
    }

    /**
     * Returns the chart that is being displayed by this viewer.
     *
     * @return The chart (possibly {@code null}).
     */
    public Chart getChart() {
        return this.canvas.getChart();
    }

    /**
     * Sets the chart to be displayed by this viewer.
     *
     * @param chart the chart ({@code null} not permitted).
     */
    public void setChart(Chart chart) {
        Args.nullNotPermitted(chart, "chart");
        this.canvas.setChart(chart);
    }

    /**
     * Returns the {@link ChartCanvas} embedded in this component.
     *
     * @return The {@code ChartCanvas} (never {@code null}).
     */
    public ChartCanvas getCanvas() {
        return this.canvas;
    }

    /**
     * Returns the context menu for this component.
     *
     * @return The context menu for this component.
     */
    public ContextMenu getContextMenu() {
        return this.contextMenu;
    }

    /**
     * Returns the rendering info from the most recent drawing of the chart.
     *
     * @return The rendering info (possibly {@code null}).
     */
    public ChartRenderingInfo getRenderingInfo() {
        return getCanvas().getRenderingInfo();
    }

    /**
     * Returns the current fill paint for the zoom rectangle.
     *
     * @return The fill paint.
     */
    public Paint getZoomFillPaint() {
        return this.zoomRectangle.getFill();
    }

    /**
     * Sets the fill paint for the zoom rectangle.
     *
     * @param paint the new paint.
     */
    public void setZoomFillPaint(Paint paint) {
        this.zoomRectangle.setFill(paint);
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        this.canvas.setLayoutX(0);
        this.canvas.setLayoutY(0);
        this.canvas.setWidth(getWidth());
        this.canvas.setHeight(getHeight());
    }

    /**
     * Registers a listener to receive {@link ChartMouseEvent} notifications
     * from the canvas embedded in this viewer.
     *
     * @param listener the listener ({@code null} not permitted).
     */
    public void addChartMouseListener(ChartMouseListenerFX listener) {
        Args.nullNotPermitted(listener, "listener");
        this.canvas.addChartMouseListener(listener);
    }

    /**
     * Removes a listener from the list of objects listening for chart mouse
     * events.
     *
     * @param listener the listener.
     */
    public void removeChartMouseListener(ChartMouseListenerFX listener) {
        Args.nullNotPermitted(listener, "listener");
        this.canvas.removeChartMouseListener(listener);
    }

    /**
     * Creates the context menu.
     *
     * @return The context menu.
     */
    private ContextMenu createContextMenu() {
        final ContextMenu menu = new ContextMenu();
        menu.setAutoHide(true);
        Menu export = new Menu("Export As");

        MenuItem pngItem = new MenuItem("PNG...");
        pngItem.setOnAction(e -> handleExportToPNG());
        export.getItems().add(pngItem);

        MenuItem jpegItem = new MenuItem("JPEG...");
        jpegItem.setOnAction(e -> handleExportToJPEG());
        export.getItems().add(jpegItem);

        if (ExportUtils.isOrsonPDFAvailable()) {
            MenuItem pdfItem = new MenuItem("PDF...");
            pdfItem.setOnAction(e -> handleExportToPDF());
            export.getItems().add(pdfItem);
        }
        if (ExportUtils.isJFreeSVGAvailable()) {
            MenuItem svgItem = new MenuItem("SVG...");
            svgItem.setOnAction(e -> handleExportToSVG());
            export.getItems().add(svgItem);
        }
        menu.getItems().add(export);
        return menu;
    }

    /**
     * A handler for the export to PDF option in the context menu.
     */
    private void handleExportToPDF() {
        ExportSize size = chooseExportSize("pt");
        if (size == null) {
            return; // user cancelled the size dialog
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export to PDF");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Portable Document Format (PDF)", "*.pdf"));
        File file = chooser.showSaveDialog(getScene().getWindow());
        if (file != null) {
            ExportUtils.writeAsPDF(this.canvas.getChart(), size.width,
                    size.height, file);
        }
    }

    /**
     * A handler for the export to SVG option in the context menu.
     */
    private void handleExportToSVG() {
        ExportSize size = chooseExportSize("px");
        if (size == null) {
            return; // user cancelled the size dialog
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export to SVG");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Scalable Vector Graphics (SVG)", "*.svg"));
        File file = chooser.showSaveDialog(getScene().getWindow());
        if (file != null) {
            ExportUtils.writeAsSVG(this.canvas.getChart(), size.width,
                    size.height, file);
        }
    }

    /**
     * A handler for the export to PNG option in the context menu.
     */
    private void handleExportToPNG() {
        ExportSize size = chooseExportSize("px", true);
        if (size == null) {
            return; // user cancelled the size dialog
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export to PNG");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Portable Network Graphics (PNG)", "*.png"));
        File file = chooser.showSaveDialog(getScene().getWindow());
        if (file != null) {
            try {
                saveAsPNG(file, size.width, size.height, size.scale);
            } catch (IOException ex) {
                // FIXME: show a dialog with the error
                throw new RuntimeException(ex);
            }
        }
    }

    /**
     * A handler for the export to JPEG option in the context menu.
     */
    private void handleExportToJPEG() {
        ExportSize size = chooseExportSize("px");
        if (size == null) {
            return; // user cancelled the size dialog
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export to JPEG");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("JPEG", "*.jpg"));
        File file = chooser.showSaveDialog(getScene().getWindow());
        if (file != null) {
            try {
                ExportUtils.writeAsJPEG(this.canvas.getChart(), size.width,
                        size.height, file);
            } catch (IOException ex) {
                // FIXME: show a dialog with the error
                throw new RuntimeException(ex);
            }
        }
    }

    /**
     * Renders a PNG at the requested pixel dimensions.  A scale factor
     * greater than 1.0 produces a higher pixel density while preserving the
     * logical chart layout (for example, 800 by 600 at scale 2 produces a
     * 1600 by 1200 PNG).  The scale affects pixel count, not DPI metadata.
     *
     * @param file   the output file ({@code null} not permitted).
     * @param width  positive logical chart width.
     * @param height positive logical chart height.
     * @param scale  finite pixel ratio of at least 1.0.
     * @throws IllegalArgumentException if the dimensions or scale are invalid
     *                                  or the resulting pixel count exceeds
     *                                  the integer range.
     * @throws IOException              if the image cannot be written.
     */
    public void saveAsPNG(File file, int width, int height, double scale)
            throws IOException {
        Objects.requireNonNull(file, "file");
        checkExportSize(width, height);
        if (!Double.isFinite(scale) || scale < 1.0) {
            throw new IllegalArgumentException(
                    "PNG scale must be finite and at least 1.0.");
        }
        long w = Math.round(width * scale);
        long h = Math.round(height * scale);
        if (w > Integer.MAX_VALUE || h > Integer.MAX_VALUE
                || w * h > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "Resulting PNG dimensions are too large.");
        }
        if (scale == 1.0) {
            ExportUtils.writeAsPNG(this.canvas.getChart(), width, height, file);
            return;
        }
        BufferedImage image = this.canvas.getChart().createBufferedImage(
                (int) w, (int) h, (double) width, (double) height, null);
        try (OutputStream out = new BufferedOutputStream(
                new FileOutputStream(file))) {
            ImageIO.write(image, "png", out);
        }
    }

    /**
     * Validates that the export dimensions are positive and, for raster
     * formats, that the pixel count fits within the integer range.
     *
     * @param width  the width.
     * @param height the height.
     * @throws IllegalArgumentException if a dimension is invalid.
     */
    private void checkExportSize(int width, int height) {
        if (width <= 0 || height <= 0
                || (long) width * height > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "Invalid export dimensions.");
        }
    }

    /**
     * Returns the current display render scale for the viewer, mirroring the
     * Swing {@code ChartPanel} behaviour of defaulting the PNG scale to the
     * screen's pixel density (e.g. 2.0 on a HiDPI display).  Falls back to
     * {@code 1.0} when the scale cannot be determined (e.g. the viewer is not
     * yet attached to a scene or window).
     *
     * @return a finite scale of at least 1.0.
     */
    private double currentRenderScale() {
        double factor = 1.0;
        if (getScene() != null && getScene().getWindow() != null) {
            Window window = getScene().getWindow();
            factor = Math.max(window.getRenderScaleX(), window.getRenderScaleY());
        }
        if (!Double.isFinite(factor) || factor < 1.0) {
            factor = 1.0;
        }
        return factor;
    }


    /**
     * Prompts the user for the export dimensions without resizing the viewer.
     * The initial values are the current viewer dimensions (or 1 if the
     * viewer has not yet been laid out).
     *
     * @param unit         the dimension unit label, e.g. "px" or "pt".
     * @param includeScale whether to include a pixel scale selector (PNG only).
     * @return the chosen size and scale, or {@code null} if the user cancels.
     */
    private ExportSize chooseExportSize(String unit, boolean includeScale) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Export Size");
        dialog.setHeaderText("Enter the export dimensions");
        ButtonType ok = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ok, ButtonType.CANCEL);

        TextField widthField = new TextField(
                Integer.toString(Math.max(1, (int) getWidth())));
        TextField heightField = new TextField(
                Integer.toString(Math.max(1, (int) getHeight())));

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        grid.setPadding(new Insets(10));
        grid.add(new Label("Width (" + unit + "):"), 0, 0);
        grid.add(widthField, 1, 0);
        grid.add(new Label("Height (" + unit + "):"), 0, 1);
        grid.add(heightField, 1, 1);

        ChoiceBox<Double> scaleBox = null;
        if (includeScale) {
            scaleBox = new ChoiceBox<>();
            scaleBox.getItems().addAll(1.0, 1.25, 1.5, 2.0, 3.0, 4.0);
            double factor = currentRenderScale();
            scaleBox.setValue(factor);
            grid.add(new Label("Scale:"), 0, 2);
            grid.add(scaleBox, 1, 2);
        }
        dialog.getDialogPane().setContent(grid);

        // 拦截非法输入，非法时 consume 阻止关闭
        dialog.getDialogPane().lookupButton(ok).addEventFilter(
                javafx.event.ActionEvent.ACTION, e -> {
                    try {
                        int w = Integer.parseInt(widthField.getText().trim());
                        int h = Integer.parseInt(heightField.getText().trim());
                        checkExportSize(w, h);
                    } catch (IllegalArgumentException ex) {
                        e.consume();
                    }
                });

        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ok) {
            return null; // user cancelled
        }
        int w = Integer.parseInt(widthField.getText().trim());
        int h = Integer.parseInt(heightField.getText().trim());
        double scale = (scaleBox != null) ? scaleBox.getValue() : 1.0;
        return new ExportSize(w, h, scale);
    }


    /**
     * Prompts the user for the export dimensions without a scale selector.
     *
     * @param unit the dimension unit label, e.g. "px" or "pt".
     * @return the chosen size, or {@code null} if the user cancels.
     */
    private ExportSize chooseExportSize(String unit) {
        return chooseExportSize(unit, false);
    }

    /**
     * Sets the size and location of the zoom rectangle and makes it visible
     * if it wasn't already visible..  This method is provided for the use of
     * the {@link ZoomHandlerFX} class, you won't normally need to call it
     * directly.
     *
     * @param x the x-location.
     * @param y the y-location.
     * @param w the width.
     * @param h the height.
     */
    public void showZoomRectangle(double x, double y, double w, double h) {
        this.zoomRectangle.setX(x);
        this.zoomRectangle.setY(y);
        this.zoomRectangle.setWidth(w);
        this.zoomRectangle.setHeight(h);
        this.zoomRectangle.setVisible(true);
    }

    /**
     * Hides the zoom rectangle.  This method is provided for the use of the
     * {@link ZoomHandlerFX} class, you won't normally need to call it directly.
     */
    public void hideZoomRectangle() {
        this.zoomRectangle.setVisible(false);
    }

    /**
     * An immutable holder for the dimensions (and optional pixel scale)
     * chosen in the export size dialog.
     */
    private static final class ExportSize {
        private final int width;
        private final int height;
        private final double scale;

        ExportSize(int width, int height, double scale) {
            this.width = width;
            this.height = height;
            this.scale = scale;
        }
    }
}
