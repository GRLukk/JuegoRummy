module ar.unlu.rummyfinal {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;
    requires LibreriaRMIMVC;
    requires java.rmi;

    // Abre los paquetes que JavaFX necesita para reflexión (FXML controllers, etc.)
    opens ar.unlu.rummyfinal.view to javafx.fxml;
    opens ar.unlu.rummyfinal.apps to javafx.fxml;

    // Exporta los paquetes públicos del módulo
    exports ar.unlu.rummyfinal.apps;
    exports ar.unlu.rummyfinal.view;
    exports ar.unlu.rummyfinal.controller;
    exports ar.unlu.rummyfinal.model;
    exports ar.unlu.rummyfinal.exceptions;
}