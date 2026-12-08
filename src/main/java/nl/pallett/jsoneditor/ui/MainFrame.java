package nl.pallett.jsoneditor.ui;

import nl.pallett.jsoneditor.controller.EditorManager;
import nl.pallett.jsoneditor.menu.EditMenu;
import nl.pallett.jsoneditor.menu.FileMenu;
import nl.pallett.jsoneditor.menu.FindMenu;
import nl.pallett.jsoneditor.menu.ViewMenu;
import nl.pallett.jsoneditor.ui.tabs.EditorTabbedPane;
import nl.pallett.jsoneditor.view.MainView;
import org.jspecify.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;

public class MainFrame extends JFrame implements MainView {
    private final EditorManager editorManager;


    public MainFrame() {
        super("Swing JSON Editor");

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setSize(1000, 800);
        setLocationRelativeTo(null);

        EditorTabbedPane editorTabbedPane = new EditorTabbedPane();
        editorManager = new EditorManager(this, editorTabbedPane);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (editorManager.requestCloseAllDocuments()) {
                    System.exit(0);
                }
            }
        });
        installQuitHandler();

        setJMenuBar(createMenuBar());

        add(editorTabbedPane, BorderLayout.CENTER);

        // initialize with a new document
        editorManager.newDocument();

        setVisible(true);
    }

    private void installQuitHandler() {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
            return;
        }

        Desktop.getDesktop().setQuitHandler((e, response) -> {
            if (editorManager.requestCloseAllDocuments()) {
                response.performQuit();
            } else {
                response.cancelQuit();
            }
        });
    }

    private JMenuBar createMenuBar() {
        JMenuBar bar = new JMenuBar();
        bar.add(new FileMenu(editorManager));
        bar.add(new EditMenu(editorManager));
        bar.add(new ViewMenu(editorManager.getActionManager()));
        bar.add(new FindMenu(editorManager.getActionManager()));
        return bar;
    }

    @Override
    public File[] showOpenFileDialog() {
        FileDialog dialog = new FileDialog(this, "Open File", FileDialog.LOAD);
        dialog.setVisible(true);
        dialog.setMultipleMode(true);

        return dialog.getFiles();
    }

    @Override
    public @Nullable File showSaveFileDialog(String initialFilename) {
        FileDialog dialog = new FileDialog(this, "Save File", FileDialog.SAVE);
        dialog.setFile(initialFilename);
        dialog.setVisible(true);

        File[] files = dialog.getFiles();
        if (files.length == 0) {
            return null;
        } else {
            return files[0];
        }
    }

    @Override
    public UnsavedChangesChoice showUnsavedChangesDialog(String documentName) {
        String[] options = {"Save", "Don't Save", "Cancel"};
        int result = JOptionPane.showOptionDialog(this,
            "Do you want to save the changes made to \"" + documentName + "\"?",
            "Unsaved Changes",
            JOptionPane.YES_NO_CANCEL_OPTION,
            JOptionPane.WARNING_MESSAGE,
            null,
            options,
            options[0]);

        return switch (result) {
            case JOptionPane.YES_OPTION -> UnsavedChangesChoice.SAVE;
            case JOptionPane.NO_OPTION -> UnsavedChangesChoice.DISCARD;
            default -> UnsavedChangesChoice.CANCEL;
        };
    }

    public static void showError(Exception e) {
        JOptionPane.showMessageDialog(null,
            "An error occurred: " + e.getMessage(),
            "Error",
            JOptionPane.ERROR_MESSAGE);
    }

}