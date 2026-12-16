package com.methodmesh.intellij;

import com.intellij.ide.BrowserUtil;
import com.intellij.ide.ui.LafManagerListener;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.fileEditor.OpenFileDescriptor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.JBColor;
import com.intellij.ui.jcef.JBCefApp;
import com.intellij.ui.jcef.JBCefBrowser;
import com.intellij.ui.jcef.JBCefBrowserBase;
import com.intellij.ui.jcef.JBCefJSQuery;
import com.intellij.util.ui.JBUI;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.nio.file.Path;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.handler.CefLoadHandlerAdapter;
import org.jetbrains.annotations.NotNull;

public final class MethodMeshToolWindowPanel extends JPanel implements Disposable {

    private static final Color BG_SURFACE = new JBColor(new Color(0xF4, 0xF5, 0xF7), new Color(0x0C, 0x0D, 0x0F));
    private static final Color FG_MUTED = new JBColor(new Color(0x64, 0x74, 0x8B), new Color(0x8A, 0x8F, 0x98));

    private final Project project;
    private final JBCefBrowser browser;
    private final JBCefJSQuery openFileQuery;
    private final JLabel statusLabel;
    private final JPanel toolbarPanel;

    private volatile boolean pageLoaded = false;
    private volatile String currentUrl = null;
    private volatile PendingLocation pendingLocation = null;

    public MethodMeshToolWindowPanel(@NotNull Project project) {
        super(new BorderLayout());
        this.project = project;
        setBackground(BG_SURFACE);

        this.statusLabel = new JLabel("Starting MethodMesh...");
        this.statusLabel.setForeground(FG_MUTED);

        this.toolbarPanel = buildToolbar();
        add(toolbarPanel, BorderLayout.NORTH);

        ApplicationManager.getApplication().getMessageBus().connect(this)
                .subscribe(LafManagerListener.TOPIC, (LafManagerListener) source -> {
                    ApplicationManager.getApplication().invokeLater(() -> {
                        setBackground(BG_SURFACE);
                        toolbarPanel.setBackground(BG_SURFACE);
                        statusLabel.setForeground(FG_MUTED);
                        pushThemeToBrowser(currentIdeTheme());
                    });
                });

        if (!JBCefApp.isSupported()) {
            this.browser = null;
            this.openFileQuery = null;
            JLabel fallback = new JLabel("JCEF is not supported in this IDE runtime. Use 'External Browser' above.");
            fallback.setForeground(FG_MUTED);
            fallback.setBorder(JBUI.Borders.empty(16));
            add(fallback, BorderLayout.CENTER);
            bootBackend(false);
            return;
        }

        this.browser = new JBCefBrowser();
        this.openFileQuery = JBCefJSQuery.create((JBCefBrowserBase) browser);
        this.openFileQuery.addHandler(payload -> {
            handleOpenFileFromJs(payload);
            return null;
        });

        Disposer.register(this, openFileQuery);
        Disposer.register(this, browser);

        browser.getJBCefClient().addLoadHandler(new CefLoadHandlerAdapter() {
            @Override
            public void onLoadEnd(CefBrowser cefBrowser, CefFrame frame, int httpStatusCode) {
                if (!frame.isMain() || currentUrl == null) {
                    return;
                }
                String loadedUrl = frame.getURL();
                if (loadedUrl == null || !loadedUrl.startsWith(currentUrl)) {
                    return;
                }
                pageLoaded = true;
                injectIdeBridge(cefBrowser);
                flushPendingLocation(cefBrowser);
            }
        }, browser.getCefBrowser());

        browser.loadHTML(buildLoadingHtml("Starting MethodMesh local analyzer..."));
        add(browser.getComponent(), BorderLayout.CENTER);

        bootBackend(false);
    }

    private JPanel buildToolbar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(BG_SURFACE);
        bar.setBorder(JBUI.Borders.empty(4, 8));

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.setOpaque(false);

        JButton reloadBtn = new JButton("Reload UI");
        reloadBtn.setFocusable(false);
        reloadBtn.addActionListener(e -> {
            if (browser != null && currentUrl != null) {
                pageLoaded = false;
                browser.loadURL(currentUrl);
            }
        });

        JButton externalBtn = new JButton("External Browser");
        externalBtn.setFocusable(false);
        externalBtn.addActionListener(e -> {
            String url = currentUrl != null
                    ? currentUrl
                    : MethodMeshBackendService.getInstance(project).getBaseUrlIfRunning();
            if (url != null) {
                BrowserUtil.browse(url);
            }
        });

        JButton restartBtn = new JButton("Restart Backend");
        restartBtn.setFocusable(false);
        restartBtn.addActionListener(e -> bootBackend(true));

        right.add(reloadBtn);
        right.add(externalBtn);
        right.add(restartBtn);

        bar.add(statusLabel, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private void bootBackend(boolean forceRestart) {
        pageLoaded = false;
        statusLabel.setText(forceRestart ? "Restarting MethodMesh..." : "Starting MethodMesh...");
        if (browser != null) {
            browser.loadHTML(buildLoadingHtml(
                    forceRestart ? "Restarting MethodMesh analyzer..." : "Indexing project with MethodMesh..."
            ));
        }

        MethodMeshBackendService service = MethodMeshBackendService.getInstance(project);
        var future = forceRestart ? service.restart() : service.ensureStarted();

        future.whenComplete((url, err) -> ApplicationManager.getApplication().invokeLater(() -> {
            if (err != null) {
                Throwable cause = err.getCause() != null ? err.getCause() : err;
                String msg = cause.getMessage() != null ? cause.getMessage() : cause.toString();
                statusLabel.setText("Backend error");
                if (browser != null) {
                    browser.loadHTML(buildErrorHtml(msg));
                }
                return;
            }
            this.currentUrl = url;
            statusLabel.setText("Connected · " + url);
            if (browser != null) {
                String separator = url.contains("?") ? "&" : "?";
                browser.loadURL(url + separator + "theme=" + currentIdeTheme());
            }
        }));
    }

    public void openAtLocation(@NotNull String relativeFilePath, int line) {
        PendingLocation loc = new PendingLocation(relativeFilePath, Math.max(1, line));
        this.pendingLocation = loc;

        if (browser != null && pageLoaded && currentUrl != null) {
            flushPendingLocation(browser.getCefBrowser());
        } else if (currentUrl == null) {
            bootBackend(false);
        }
    }

    private static String currentIdeTheme() {
        return JBColor.isBright() ? "light" : "dark";
    }

    private void pushThemeToBrowser(String theme) {
        if (browser != null && pageLoaded) {
            CefBrowser cef = browser.getCefBrowser();
            String js = "window.__methodMeshIdeTheme = '" + theme + "';"
                    + "if (typeof window.__methodMeshSetTheme === 'function') {"
                    + "  window.__methodMeshSetTheme('" + theme + "');"
                    + "}";
            cef.executeJavaScript(js, cef.getURL(), 0);
        }
    }

    private void injectIdeBridge(CefBrowser cefBrowser) {
        if (openFileQuery == null) {
            return;
        }
        String theme = currentIdeTheme();
        String js = "window.__methodMeshIdeOpenFile = function(filePath, line) {"
                + "  var payload = String(filePath || '') + '::' + String(line || 1);"
                + "  " + openFileQuery.inject("payload")
                + "};"
                + "window.__methodMeshIdeTheme = '" + theme + "';"
                + "if (typeof window.__methodMeshSetTheme === 'function') {"
                + "  window.__methodMeshSetTheme('" + theme + "');"
                + "}";
        cefBrowser.executeJavaScript(js, cefBrowser.getURL(), 0);
    }

    private void flushPendingLocation(CefBrowser cefBrowser) {
        PendingLocation loc = this.pendingLocation;
        if (loc == null) {
            return;
        }
        this.pendingLocation = null;
        String escapedPath = loc.relativeFilePath()
                .replace("\\", "\\\\")
                .replace("'", "\\'");
        String js = "if (typeof window.__methodMeshOpenAt === 'function') {"
                + "  window.__methodMeshOpenAt('" + escapedPath + "', " + loc.line() + ");"
                + "}";
        cefBrowser.executeJavaScript(js, cefBrowser.getURL(), 0);
    }

    private void handleOpenFileFromJs(String payload) {
        if (payload == null || payload.isBlank()) {
            return;
        }
        int sep = payload.lastIndexOf("::");
        String relPath = sep >= 0 ? payload.substring(0, sep) : payload;
        int line = 1;
        if (sep >= 0 && sep + 2 < payload.length()) {
            try {
                line = Math.max(1, Integer.parseInt(payload.substring(sep + 2).trim()));
            } catch (NumberFormatException ignored) {
                line = 1;
            }
        }

        String basePath = project.getBasePath();
        if (basePath == null || basePath.isBlank()) {
            return;
        }

        Path targetPath = Path.of(basePath).resolve(relPath).normalize();
        int targetLine = line;
        ApplicationManager.getApplication().invokeLater(() -> {
            VirtualFile vFile = LocalFileSystem.getInstance().findFileByNioFile(targetPath);
            if (vFile != null) {
                new OpenFileDescriptor(project, vFile, Math.max(0, targetLine - 1), 0).navigate(true);
            }
        });
    }

    private String buildLoadingHtml(String message) {
        return "<!doctype html><html><body style='margin:0;height:100vh;display:flex;align-items:center;"
                + "justify-content:center;background:#08090A;color:#8A8F98;font-family:-apple-system,Segoe UI,sans-serif;"
                + "font-size:13px;'><div style='text-align:center'>"
                + "<div style='color:#F7F8F8;font-weight:600;margin-bottom:8px;letter-spacing:-0.01em'>MethodMesh</div>"
                + "<div>" + escapeHtml(message) + "</div>"
                + "</div></body></html>";
    }

    private String buildErrorHtml(String error) {
        return "<!doctype html><html><body style='margin:0;padding:24px;background:#08090A;color:#F2B8B5;"
                + "font-family:-apple-system,Segoe UI,sans-serif;font-size:13px;line-height:1.5'>"
                + "<div style='color:#E5484D;font-weight:600;margin-bottom:8px'>MethodMesh failed to start</div>"
                + "<pre style='white-space:pre-wrap;background:#161012;border:1px solid rgba(229,72,77,0.35);"
                + "padding:12px;border-radius:8px;font-family:monospace;font-size:12px'>" + escapeHtml(error) + "</pre>"
                + "</body></html>";
    }

    private String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override
    public void dispose() {
        // Browser and JSQuery disposed via Disposer parent chain
    }

    private record PendingLocation(String relativeFilePath, int line) {
    }
}
