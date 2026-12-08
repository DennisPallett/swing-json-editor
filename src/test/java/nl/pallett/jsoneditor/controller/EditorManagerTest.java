package nl.pallett.jsoneditor.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import nl.pallett.jsoneditor.model.EditorDocument;
import nl.pallett.jsoneditor.model.EditorDocument.ContentsSource;
import nl.pallett.jsoneditor.view.MainView;
import nl.pallett.jsoneditor.view.MainView.UnsavedChangesChoice;
import nl.pallett.jsoneditor.view.editor.EditorPanelView;
import nl.pallett.jsoneditor.view.editor.EditorTabbedView;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class EditorManagerTest {

    private static final String DIRTY_CONTENTS = "{\"key\": \"value\"}";

    private final MainView mainView = Mockito.mock(MainView.class);
    private final EditorTabbedView tabbedView = Mockito.mock(EditorTabbedView.class);
    private final EditorPanelView editorPanelView = Mockito.mock(EditorPanelView.class);
    private final EditorManager editorManager = new EditorManager(mainView, tabbedView);

    @TempDir
    private Path tempDir;

    @Test
    void cleanDocumentClosesWithoutPrompt() {
        givenDocument(new EditorDocument("Untitled", null));

        assertTrue(editorManager.requestCloseDocument(editorPanelView));
        verify(mainView, never()).showUnsavedChangesDialog(anyString());
    }

    @Test
    void dirtyDocumentClosesWhenChangesAreDiscarded() {
        EditorDocument document = givenDirtyDocument(null);
        when(mainView.showUnsavedChangesDialog("Untitled")).thenReturn(UnsavedChangesChoice.DISCARD);

        assertTrue(editorManager.requestCloseDocument(editorPanelView));
        verify(tabbedView).showTab(editorPanelView);
        assertTrue(document.isDirty());
    }

    @Test
    void dirtyDocumentStaysOpenWhenCloseIsCancelled() {
        givenDirtyDocument(null);
        when(mainView.showUnsavedChangesDialog("Untitled")).thenReturn(UnsavedChangesChoice.CANCEL);

        assertFalse(editorManager.requestCloseDocument(editorPanelView));
    }

    @Test
    void dirtyDocumentIsSavedBeforeClosing() throws IOException {
        Path file = tempDir.resolve("test.json");
        Files.writeString(file, "{}");
        EditorDocument document = givenDirtyDocument(file);
        when(mainView.showUnsavedChangesDialog("test.json")).thenReturn(UnsavedChangesChoice.SAVE);

        assertTrue(editorManager.requestCloseDocument(editorPanelView));
        assertEquals(DIRTY_CONTENTS, Files.readString(file));
        assertFalse(document.isDirty());
    }

    @Test
    void dirtyDocumentStaysOpenWhenSaveDialogIsCancelled() {
        EditorDocument document = givenDirtyDocument(null);
        when(mainView.showUnsavedChangesDialog("Untitled")).thenReturn(UnsavedChangesChoice.SAVE);
        when(mainView.showSaveFileDialog("Untitled")).thenReturn(null);

        assertFalse(editorManager.requestCloseDocument(editorPanelView));
        assertTrue(document.isDirty());
    }

    @Test
    void allDocumentsCloseWhenEveryDirtyDocumentIsResolved() {
        EditorPanelView cleanPanel = givenPanel(new EditorDocument("clean", null));
        EditorPanelView dirtyPanel = givenPanel(dirtyDocument("dirty"));
        when(tabbedView.getEditorPanels()).thenReturn(List.of(cleanPanel, dirtyPanel));
        when(mainView.showUnsavedChangesDialog("dirty")).thenReturn(UnsavedChangesChoice.DISCARD);

        assertTrue(editorManager.requestCloseAllDocuments());
        verify(mainView, never()).showUnsavedChangesDialog("clean");
    }

    @Test
    void closingAllDocumentsStopsAtFirstCancel() {
        EditorPanelView firstPanel = givenPanel(dirtyDocument("first"));
        EditorPanelView secondPanel = givenPanel(dirtyDocument("second"));
        when(tabbedView.getEditorPanels()).thenReturn(List.of(firstPanel, secondPanel));
        when(mainView.showUnsavedChangesDialog("first")).thenReturn(UnsavedChangesChoice.CANCEL);

        assertFalse(editorManager.requestCloseAllDocuments());
        verify(mainView, never()).showUnsavedChangesDialog("second");
    }

    private EditorPanelView givenPanel(EditorDocument document) {
        EditorPanelView panel = Mockito.mock(EditorPanelView.class);
        when(panel.getEditorDocument()).thenReturn(document);
        return panel;
    }

    private EditorDocument dirtyDocument(String name) {
        EditorDocument document = new EditorDocument(name, null);
        document.setContents(DIRTY_CONTENTS, ContentsSource.OTHER);
        return document;
    }

    private EditorDocument givenDirtyDocument(@Nullable Path file) {
        String name = file == null ? "Untitled" : file.getFileName().toString();
        EditorDocument document = new EditorDocument(name, file);
        document.setContents(DIRTY_CONTENTS, ContentsSource.OTHER);
        givenDocument(document);
        return document;
    }

    private void givenDocument(EditorDocument document) {
        when(editorPanelView.getEditorDocument()).thenReturn(document);
    }
}
