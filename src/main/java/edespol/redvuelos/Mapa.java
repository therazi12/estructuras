/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package edespol.redvuelos;

import com.teamdev.jxbrowser.browser.Browser;
import com.teamdev.jxbrowser.engine.Engine;
import com.teamdev.jxbrowser.engine.EngineOptions;
import com.teamdev.jxbrowser.engine.RenderingMode;
import com.teamdev.jxbrowser.view.javafx.BrowserView;
import edespol.redvuelos.dominio.Aeropuerto;
import edespol.redvuelos.dominio.Vuelo;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

public class Mapa extends Application {

    private Browser browser;
    private Engine engine;

    @Override
    public void start(Stage stage) {
        try {
            // ✅ INICIAR SERVIDOR WEB PRIMERO
            WebServer.start();
            
            // ✅ INICIALIZAR FIREBASE
            FirebaseConfig.initFirebase();
            System.out.println("Firebase inicializado correctamente");

        } catch (IOException e) {
            System.err.println("Error al inicializar Firebase: " + e.getMessage());
            mostrarErrorFirebase(stage);
            return;
        }

        // Engine de JxBrowser
        engine = Engine.newInstance(
                EngineOptions.newBuilder(RenderingMode.HARDWARE_ACCELERATED)
                        .licenseKey("OK6AEKNYF41NZFIP4Q91OV3MD2T0I7RRJ7735VPC9H9LARBCD97CGJPIBE5TQNWR6EB6V1EKKUAJXP4UJTC2MFTAMGWFQN2JHOK701JNU4LV5A6SF4KFR0FWXPJIZRKJ34QM6UDKRB3103YFD")
                        .build()
        );
        browser = engine.newBrowser();
        BrowserView view = BrowserView.newInstance(browser);

        // ✅ CARGAR DESDE SERVIDOR WEB EN VEZ DE ARCHIVO LOCAL
        browser.navigation().loadUrl("http://localhost:8080/");

        // Menú lateral
        VBox menu = new VBox(10);
        menu.setPadding(new Insets(10));
        menu.setPrefWidth(250);

        Label lblAeropuertos = new Label("Aeropuertos");
        Button btnAgregarAeropuerto = new Button("Agregar");
        Button btnEditarAeropuerto = new Button("Editar");
        Button btnEliminarAeropuerto = new Button("Eliminar");

        Label lblVuelos = new Label("Vuelos");
        Button btnAgregarVuelo = new Button("Agregar");
        Button btnEditarVuelo = new Button("Editar");
        Button btnEliminarVuelo = new Button("Eliminar");

        // Botón para recargar el mapa
        Button btnRecargarMapa = new Button("Recargar Mapa");
        btnRecargarMapa.setOnAction(e -> cargarMapa());

        menu.getChildren().addAll(
                lblAeropuertos, btnAgregarAeropuerto, btnEditarAeropuerto, btnEliminarAeropuerto,
                new Separator(),
                lblVuelos, btnAgregarVuelo, btnEditarVuelo, btnEliminarVuelo,
                new Separator(),
                btnRecargarMapa
        );

        // Eventos de botones - Aeropuertos
        btnAgregarAeropuerto.setOnAction(e -> mostrarFormularioAgregarAeropuerto(stage));
        btnEditarAeropuerto.setOnAction(e -> mostrarFormularioEditarAeropuerto(stage));
        btnEliminarAeropuerto.setOnAction(e -> mostrarFormularioEliminarAeropuerto(stage));

        // Eventos de botones - Vuelos
        btnAgregarVuelo.setOnAction(e -> mostrarFormularioAgregarVuelo(stage));
        btnEditarVuelo.setOnAction(e -> mostrarFormularioEditarVuelo(stage));
        btnEliminarVuelo.setOnAction(e -> mostrarFormularioEliminarVuelo(stage));

        // Layout principal
        HBox root = new HBox();
        root.getChildren().addAll(menu, view);
        HBox.setHgrow(view, Priority.ALWAYS);

        Scene scene = new Scene(root, 1200, 800);
        stage.setTitle("Mapa de Google con Red de Vuelos");
        stage.setScene(scene);
        
        // ✅ CERRAR ELEGANTEMENTE AL SALIR
        stage.setOnCloseRequest(event -> {
            WebServer.stop();
            if (engine != null) {
                engine.close();
            }
        });
        
        stage.show();

        // Cargar mapa después de mostrar la ventana
        cargarMapa();
    }

    // =====================================
    // 🔹 Método para mostrar error de Firebase
    // =====================================
    private void mostrarErrorFirebase(Stage stage) {
        VBox errorBox = new VBox(10);
        errorBox.setPadding(new Insets(20));
        errorBox.setAlignment(Pos.CENTER);
        
        Label errorLabel = new Label("Error al conectar con la base de datos Firebase");
        errorLabel.setStyle("-fx-text-fill: red; -fx-font-size: 14px;");
        
        TextArea errorDetails = new TextArea();
        errorDetails.setEditable(false);
        errorDetails.setPrefHeight(100);
        
        Button btnSalir = new Button("Salir");
        btnSalir.setOnAction(e -> stage.close());
        
        errorBox.getChildren().addAll(errorLabel, errorDetails, btnSalir);
        
        Scene errorScene = new Scene(errorBox, 400, 200);
        stage.setScene(errorScene);
        stage.show();
    }

    private void cargarMapa() {
        try {
            List<Aeropuerto> aeropuertos = Persistencia.cargarAeropuertos();
            List<Vuelo> vuelos = Persistencia.cargarVuelos();

            String aeropuertosJson = convertirAeropuertosAJson(aeropuertos);
            String vuelosJson = convertirVuelosAJson(vuelos);

            // JS que espera a que el mapa esté listo antes de dibujar
           String js = "if (typeof waitMapReady !== 'undefined') { " +
                       "waitMapReady(function() { " +
                       "updateMapData(JSON.parse('" + escapeJavaScript(aeropuertosJson) + "'), " +
                       "JSON.parse('" + escapeJavaScript(vuelosJson) + "')); }); " +
                       "} else { " +
                       "setTimeout(function() { " +
                       "updateMapData(JSON.parse('" + escapeJavaScript(aeropuertosJson) + "'), " +
                       "JSON.parse('" + escapeJavaScript(vuelosJson) + "')); }, 1000); " +
                       "}";

            browser.mainFrame().ifPresent(frame -> frame.executeJavaScript(js));

            System.out.println("✅ Datos enviados al mapa");

        } catch (Exception ex) {
            ex.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR, "Error al cargar el mapa: " + ex.getMessage());
            alert.show();
        }
    }

    // =====================================
    // 🔹 Métodos utilitarios para JSON
    // =====================================
   private String convertirAeropuertosAJson(List<Aeropuerto> aeropuertos) {
    StringBuilder json = new StringBuilder("[");
    for (int i = 0; i < aeropuertos.size(); i++) {
        Aeropuerto a = aeropuertos.get(i);
        json.append(String.format(
                Locale.US,
                "{\"codigo\":\"%s\",\"nombre\":\"%s\",\"ciudad\":\"%s\",\"pais\":\"%s\",\"latitud\":%.6f,\"longitud\":%.6f}",
                escapeJson(a.getCodigo()),
                escapeJson(a.getNombre()),
                escapeJson(a.getCiudad()),
                escapeJson(a.getPais()),
                a.getLatitud(),
                a.getLongitud()
        ));
        if (i < aeropuertos.size() - 1) json.append(",");
    }
    json.append("]");
    return json.toString();
}

private String convertirVuelosAJson(List<Vuelo> vuelos) {
    StringBuilder json = new StringBuilder("[");
    for (int i = 0; i < vuelos.size(); i++) {
        Vuelo v = vuelos.get(i);
        json.append(String.format(
                Locale.US,
                "{\"origenCodigo\":\"%s\",\"destinoCodigo\":\"%s\",\"aerolineaCodigo\":\"%s\"," +
                "\"distanciaKm\":%.2f,\"duracionMin\":%d,\"costoUsd\":%.2f,\"horaSalida\":\"%s\"}",
                escapeJson(v.getOrigenCodigo()),
                escapeJson(v.getDestinoCodigo()),
                escapeJson(v.getAerolineaCodigo()),
                v.getDistanciaKm(),
                v.getDuracionMin(),
                v.getCostoUsd(),
                escapeJson(v.getHoraSalida())
        ));
        if (i < vuelos.size() - 1) json.append(",");
    }
    json.append("]");
    return json.toString();
}

    private String escapeJson(String input) {
        if (input == null) return "";
        return input.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private String escapeJavaScript(String input) {
        return input.replace("'", "\\'");
    }

    // =====================================
    // 🔹 Formulario Agregar Aeropuerto
    // =====================================
    private void mostrarFormularioAgregarAeropuerto(Stage owner) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Agregar Aeropuerto");

        VBox vbox = new VBox(10);
        vbox.setPadding(new Insets(10));

        TextField txtCodigo = new TextField();
        TextField txtNombre = new TextField();
        TextField txtCiudad = new TextField();
        TextField txtPais = new TextField();
        TextField txtLat = new TextField();
        TextField txtLon = new TextField();
        Button btnGuardar = new Button("Agregar");

        vbox.getChildren().addAll(
                new Label("Código* (3-4 letras):"), txtCodigo,
                new Label("Nombre*:"), txtNombre,
                new Label("Ciudad:"), txtCiudad,
                new Label("País:"), txtPais,
                new Label("Latitud* (ej: -0.1807):"), txtLat,
                new Label("Longitud* (ej: -78.4678):"), txtLon,
                btnGuardar
        );

        btnGuardar.setOnAction(e -> {
            try {
                if(txtCodigo.getText().isEmpty() || txtNombre.getText().isEmpty() ||
                   txtLat.getText().isEmpty() || txtLon.getText().isEmpty()) {
                    Alert alert = new Alert(Alert.AlertType.WARNING,
                            "Complete los campos obligatorios (*)");
                    alert.show();
                    return;
                }

                // Verificar si el código ya existe
                if (Persistencia.aeropuertoExiste(txtCodigo.getText().trim())) {
                    Alert alert = new Alert(Alert.AlertType.WARNING,
                            "Ya existe un aeropuerto con este código");
                    alert.show();
                    return;
                }

                Aeropuerto a = new Aeropuerto();
                a.setCodigo(txtCodigo.getText().trim().toUpperCase());
                a.setNombre(txtNombre.getText().trim());
                a.setCiudad(txtCiudad.getText().trim());
                a.setPais(txtPais.getText().trim());
                a.setLatitud(Double.parseDouble(txtLat.getText().trim()));
                a.setLongitud(Double.parseDouble(txtLon.getText().trim()));

                Persistencia.guardarAeropuerto(a);
                dialog.close();
                cargarMapa(); // ✅ ACTUALIZAR MAPA
                Alert alert = new Alert(Alert.AlertType.INFORMATION, "Aeropuerto agregado correctamente");
                alert.show();

            } catch(NumberFormatException ex) {
                Alert alert = new Alert(Alert.AlertType.ERROR, "Latitud y Longitud deben ser números válidos");
                alert.show();
            } catch(Exception ex) {
                ex.printStackTrace();
                Alert alert = new Alert(Alert.AlertType.ERROR, "Error: " + ex.getMessage());
                alert.show();
            }
        });

        dialog.setScene(new Scene(vbox, 350, 400));
        dialog.showAndWait();
    }

    // =====================================
    // 🔹 Formulario Editar Aeropuerto
    // =====================================
    private void mostrarFormularioEditarAeropuerto(Stage owner) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Editar Aeropuerto");

        VBox vbox = new VBox(10);
        vbox.setPadding(new Insets(10));

        TextField txtCodigo = new TextField();
        Button btnBuscar = new Button("Buscar");

        TextField txtNombre = new TextField();
        TextField txtCiudad = new TextField();
        TextField txtPais = new TextField();
        TextField txtLat = new TextField();
        TextField txtLon = new TextField();
        Button btnGuardar = new Button("Guardar Cambios");
        btnGuardar.setDisable(true);

        vbox.getChildren().addAll(
                new Label("Código del aeropuerto a editar*:"), txtCodigo,
                btnBuscar,
                new Label("Nombre*:"), txtNombre,
                new Label("Ciudad:"), txtCiudad,
                new Label("País:"), txtPais,
                new Label("Latitud*:"), txtLat,
                new Label("Longitud*:"), txtLon,
                btnGuardar
        );

        btnBuscar.setOnAction(e -> {
            try {
                String codigo = txtCodigo.getText().trim().toUpperCase();
                if(codigo.isEmpty()) { 
                    new Alert(Alert.AlertType.WARNING, "Ingrese un código").show(); 
                    return; 
                }

                Aeropuerto a = Persistencia.buscarAeropuertoPorCodigo(codigo);

                if(a == null) { 
                    new Alert(Alert.AlertType.ERROR, "Aeropuerto no encontrado").show(); 
                    return; 
                }

                txtNombre.setText(a.getNombre());
                txtCiudad.setText(a.getCiudad());
                txtPais.setText(a.getPais());
                txtLat.setText(String.valueOf(a.getLatitud()));
                txtLon.setText(String.valueOf(a.getLongitud()));
                btnGuardar.setDisable(false);

            } catch(Exception ex) { 
                ex.printStackTrace(); 
                new Alert(Alert.AlertType.ERROR, "Error: "+ex.getMessage()).show(); 
            }
        });

        btnGuardar.setOnAction(e -> {
            try {
                if(txtNombre.getText().isEmpty() || txtLat.getText().isEmpty() || txtLon.getText().isEmpty()) {
                    new Alert(Alert.AlertType.WARNING, "Complete los campos obligatorios").show();
                    return;
                }
                
                Aeropuerto a = new Aeropuerto();
                a.setCodigo(txtCodigo.getText().trim().toUpperCase());
                a.setNombre(txtNombre.getText().trim());
                a.setCiudad(txtCiudad.getText().trim());
                a.setPais(txtPais.getText().trim());
                a.setLatitud(Double.parseDouble(txtLat.getText().trim()));
                a.setLongitud(Double.parseDouble(txtLon.getText().trim()));

                Persistencia.guardarAeropuerto(a);
                dialog.close();
                cargarMapa(); // ✅ ACTUALIZAR MAPA
                new Alert(Alert.AlertType.INFORMATION,"Aeropuerto actualizado correctamente").show();

            } catch(NumberFormatException ex) {
                new Alert(Alert.AlertType.ERROR, "Latitud y Longitud deben ser números válidos").show();
            } catch(Exception ex) { 
                ex.printStackTrace(); 
                new Alert(Alert.AlertType.ERROR, "Error: "+ex.getMessage()).show(); 
            }
        });

        dialog.setScene(new Scene(vbox, 350, 450));
        dialog.showAndWait();
    }

    // =====================================
    // 🔹 Formulario Eliminar Aeropuerto
    // =====================================
    private void mostrarFormularioEliminarAeropuerto(Stage owner) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Eliminar Aeropuerto");

        VBox vbox = new VBox(10);
        vbox.setPadding(new Insets(10));

        TextField txtCodigo = new TextField();
        Button btnBuscar = new Button("Buscar");
        Label lblInfo = new Label();
        Button btnEliminar = new Button("Eliminar");
        btnEliminar.setDisable(true);

        vbox.getChildren().addAll(
                new Label("Código del aeropuerto:"), txtCodigo,
                btnBuscar, lblInfo, btnEliminar
        );

        btnBuscar.setOnAction(e -> {
            try {
                String codigo = txtCodigo.getText().trim().toUpperCase();
                if(codigo.isEmpty()) { 
                    new Alert(Alert.AlertType.WARNING, "Ingrese código").show(); 
                    return; 
                }
                
                Aeropuerto a = Persistencia.buscarAeropuertoPorCodigo(codigo);
                if(a == null) {
                    lblInfo.setText("Aeropuerto no encontrado");
                    lblInfo.setStyle("-fx-text-fill: red;");
                    btnEliminar.setDisable(true);
                } else {
                    lblInfo.setText("Encontrado: " + a.getNombre() + " - " + a.getCiudad() + ", " + a.getPais());
                    lblInfo.setStyle("-fx-text-fill: green;");
                    btnEliminar.setDisable(false);
                }
            } catch(Exception ex){ 
                ex.printStackTrace(); 
                new Alert(Alert.AlertType.ERROR,"Error: "+ex.getMessage()).show(); 
            }
        });

        btnEliminar.setOnAction(e -> {
            try {
                String codigo = txtCodigo.getText().trim().toUpperCase();
                
                // Confirmación antes de eliminar
                Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION, 
                    "¿Está seguro de eliminar el aeropuerto " + codigo + "?");
                confirmacion.showAndWait().ifPresent(response -> {
                    if (response == ButtonType.OK) {
                        try {
                            Persistencia.eliminarAeropuerto(codigo);
                            dialog.close();
                            cargarMapa(); // ✅ ACTUALIZAR MAPA
                            new Alert(Alert.AlertType.INFORMATION, "Aeropuerto eliminado correctamente").show();
                        } catch (Exception ex) {
                            ex.printStackTrace();
                            new Alert(Alert.AlertType.ERROR,"Error al eliminar: "+ex.getMessage()).show();
                        }
                    }
                });
            } catch(Exception ex){ 
                ex.printStackTrace(); 
                new Alert(Alert.AlertType.ERROR,"Error: "+ex.getMessage()).show(); 
            }
        });

        dialog.setScene(new Scene(vbox, 350, 200));
        dialog.showAndWait();
    }

    // =====================================
    // 🔹 Formulario Agregar Vuelo
    // =====================================
    private void mostrarFormularioAgregarVuelo(Stage owner) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Agregar Vuelo");

        VBox vbox = new VBox(10);
        vbox.setPadding(new Insets(10));

        TextField txtOrigen = new TextField();
        TextField txtDestino = new TextField();
        TextField txtAerolinea = new TextField();
        TextField txtDistancia = new TextField();
        TextField txtDuracion = new TextField();
        TextField txtCosto = new TextField();
        TextField txtHoraSalida = new TextField();
        Button btnGuardar = new Button("Agregar");

        vbox.getChildren().addAll(
                new Label("Código Origen* (3-4 letras):"), txtOrigen,
                new Label("Código Destino* (3-4 letras):"), txtDestino,
                new Label("Código Aerolínea:"), txtAerolinea,
                new Label("Distancia (km):"), txtDistancia,
                new Label("Duración (min):"), txtDuracion,
                new Label("Costo (USD):"), txtCosto,
                new Label("Hora Salida (HH:MM):"), txtHoraSalida,
                btnGuardar
        );

        btnGuardar.setOnAction(e -> {
            try {
                if(txtOrigen.getText().isEmpty() || txtDestino.getText().isEmpty()) {
                    new Alert(Alert.AlertType.WARNING,"Complete códigos de origen y destino").show(); 
                    return;
                }
                
                // Verificar que los aeropuertos existan
                if (!Persistencia.aeropuertoExiste(txtOrigen.getText().trim().toUpperCase())) {
                    new Alert(Alert.AlertType.ERROR,"El aeropuerto de origen no existe").show(); 
                    return;
                }
                if (!Persistencia.aeropuertoExiste(txtDestino.getText().trim().toUpperCase())) {
                    new Alert(Alert.AlertType.ERROR,"El aeropuerto de destino no existe").show(); 
                    return;
                }

                Vuelo v = new Vuelo();
                v.setOrigenCodigo(txtOrigen.getText().trim().toUpperCase());
                v.setDestinoCodigo(txtDestino.getText().trim().toUpperCase());
                v.setAerolineaCodigo(txtAerolinea.getText().trim());
                
                // Valores por defecto si están vacíos
                v.setDistanciaKm(txtDistancia.getText().isEmpty() ? 0 : Double.parseDouble(txtDistancia.getText().trim()));
                v.setDuracionMin(txtDuracion.getText().isEmpty() ? 0 : Integer.parseInt(txtDuracion.getText().trim()));
                v.setCostoUsd(txtCosto.getText().isEmpty() ? 0 : Double.parseDouble(txtCosto.getText().trim()));
                v.setHoraSalida(txtHoraSalida.getText().trim());

                Persistencia.guardarVuelo(v);
                dialog.close();
                cargarMapa(); // ✅ ACTUALIZAR MAPA
                new Alert(Alert.AlertType.INFORMATION,"Vuelo agregado correctamente").show();
            } catch(NumberFormatException ex) {
                new Alert(Alert.AlertType.ERROR,"Distancia, duración y costo deben ser números válidos").show();
            } catch(Exception ex){ 
                ex.printStackTrace(); 
                new Alert(Alert.AlertType.ERROR,"Error: "+ex.getMessage()).show(); 
            }
        });

        dialog.setScene(new Scene(vbox, 350, 450));
        dialog.showAndWait();
    }

    // =====================================
    // 🔹 Formulario Eliminar Vuelo
    // =====================================
    private void mostrarFormularioEliminarVuelo(Stage owner) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Eliminar Vuelo");

        VBox vbox = new VBox(10);
        vbox.setPadding(new Insets(10));

        Label lblInfo = new Label("Esta funcionalidad requiere\nimplementación adicional");
        Button btnCerrar = new Button("Cerrar");
        btnCerrar.setOnAction(e -> dialog.close());

        vbox.getChildren().addAll(lblInfo, btnCerrar);
        dialog.setScene(new Scene(vbox, 250, 100));
        dialog.showAndWait();
    }

    private void mostrarFormularioEditarVuelo(Stage owner) {
        mostrarFormularioEliminarVuelo(owner);
    }

    public static void main(String[] args) {
        // Primero probar la conexión a Firebase
        try {
            System.out.println("🔹 Intentando conectar con Firebase...");
            FirebaseConfig.initFirebase();
            System.out.println("✅ Firebase conectado exitosamente");
            
            // Ahora lanzar la aplicación JavaFX
            launch(args);
            
        } catch (IOException e) {
            System.err.println("❌ Error crítico: No se pudo conectar con Firebase");
            System.err.println("Mensaje: " + e.getMessage());
            
            // Mostrar ventana de error
            Platform.runLater(() -> {
                Stage errorStage = new Stage();
                VBox errorBox = new VBox(10);
                errorBox.setPadding(new Insets(20));
                errorBox.setAlignment(Pos.CENTER);
                
                Label title = new Label("Error de Conexión");
                title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: red;");
                
                TextArea errorDetails = new TextArea();
                errorDetails.setText("No se pudo conectar con la base de datos Firebase.\n\n" +
                                   "Causa: " + e.getMessage() + "\n\n" +
                                   "Verifique:\n" +
                                   "1. El archivo serviceAccountKey.json existe\n" +
                                   "2. La configuración de Firebase es correcta\n" +
                                   "3. Tiene conexión a internet");
                errorDetails.setEditable(false);
                errorDetails.setPrefSize(400, 200);
                
                Button btnExit = new Button("Salir");
                btnExit.setOnAction(event -> System.exit(1));
                
                errorBox.getChildren().addAll(title, errorDetails, btnExit);
                errorStage.setScene(new Scene(errorBox));
                errorStage.setTitle("Error de Conexión");
                errorStage.show();
            });
        }
    }
}