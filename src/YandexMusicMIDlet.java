import javax.microedition.midlet.*;
import javax.microedition.lcdui.*;
import javax.microedition.rms.*;
import javax.microedition.media.*;
import javax.microedition.media.control.VolumeControl;
import javax.microedition.io.Connector;
import javax.microedition.io.HttpConnection;
import javax.microedition.io.file.FileConnection;
import javax.microedition.io.file.FileSystemRegistry;
import java.io.*;
import java.util.Enumeration;
import java.util.Vector;

/**
 * Nokia 5730 music player. MIDP 2.0 / CLDC 1.1 + MMAPI + optional JSR-75.
 * Jamendo public catalogue search and authorized stream playback.
 */
public class YandexMusicMIDlet extends MIDlet implements CommandListener, PlayerListener {
    private Display display;
    private List home;
    private HomeCanvas homeCanvas;
    private List trackList;
    private List folderList;
    private List favoritesList;
    private List playlistsList;
    private List jamendoList;
    private JamendoCanvas jamendoCanvas;
    private List catalogMenu;
    private Form nowForm;
    private PlayerCanvas playerCanvas;
    private TextField urlField;
    private Gauge volumeGauge;
    private Gauge seekGauge;
    private String currentUrl = "";
    private String currentTitle = "Нет композиции";
    private String currentFolder = "";
    private Player player;
    private InputStream activeStream;
    private FileConnection activeFile;
    private HttpConnection activeHttp;
    private VolumeControl volume;
    private boolean volumeUnavailable = false;
    private boolean paused = false;
    private boolean repeat = false;
    private boolean shuffle = false;
    private long duration = -1;
    private Vector library = new Vector();
    private Vector queue = new Vector();
    private Vector queueTitles = new Vector();
    private Vector jamendoUrls = new Vector();
    private Vector jamendoTitles = new Vector();
    private Vector jamendoLicenses = new Vector();
    private Vector jamendoArtists = new Vector();
    private Vector jamendoCoverUrls = new Vector();
    private Vector jamendoCovers = new Vector();
    private String jamendoClientId = "";
    private String jamendoMode = "popular";
    private String jamendoQuery = "";
    private String jamendoGenre = "";
    private String jamendoCatalogTitle = "Популярные";
    private int jamendoOffset = 0;
    private boolean jamendoHasMore = false;
    private Vector favorites = new Vector();
    private Vector playlists = new Vector();
    private int queueIndex = -1;
    private static final String LIBRARY_STORE = "YM_LIBRARY";
    private static final String FAVORITES_STORE = "YM_FAV";
    private static final String PLAYLIST_STORE = "YM_LISTS";
    private static final String CONFIG_STORE = "OM_CONFIG";

    private static final Command BACK = new Command("Назад", Command.BACK, 1);
    private static final Command OPEN = new Command("Открыть", Command.OK, 1);
    private static final Command PLAY = new Command("Играть", Command.OK, 1);
    private static final Command PAUSE = new Command("Пауза", Command.SCREEN, 1);
    private static final Command NEXT = new Command("Далее", Command.SCREEN, 2);
    private static final Command PREV = new Command("Назад трек", Command.SCREEN, 2);
    private static final Command STOP = new Command("Стоп", Command.STOP, 3);
    private static final Command ADD = new Command("В библиотеку", Command.SCREEN, 2);
    private static final Command FAVORITE = new Command("В избранное", Command.SCREEN, 3);
    private static final Command REMOVE = new Command("Удалить", Command.ITEM, 3);
    private static final Command SEARCH = new Command("Найти", Command.OK, 1);
    private static final Command SAVE = new Command("Сохранить", Command.OK, 1);
    private static final Command NEW_LIST = new Command("Новый плейлист", Command.SCREEN, 2);
    private static final Command ADD_TO_LIST = new Command("Добавить текущий", Command.SCREEN, 2);
    private static final Command CLEAR = new Command("Очистить", Command.SCREEN, 4);
    private static final Command MORE = new Command("Ещё треки", Command.SCREEN, 4);
    private static final Command SCAN = new Command("Сканировать всю память", Command.SCREEN, 3);
    private static final Command SCAN_FOLDER = new Command("Сканировать эту папку", Command.SCREEN, 2);

    public void startApp() {
        display = Display.getDisplay(this);
        loadData();
        loadConfig();
        showHome();
    }

    public void pauseApp() { }
    public void destroyApp(boolean unconditional) {
        stopPlayer();
        saveData();
    }

    private void showHome() {
        if (homeCanvas == null) homeCanvas = new HomeCanvas();
        display.setCurrent(homeCanvas);
        homeCanvas.repaint();
    }

    private void openHomeSelection(int index) {
        if (index == 0) showSearch();
        else if (index == 1) showCatalogMenu();
        else if (index == 2) showLibrary();
        else if (index == 3) showFavorites();
        else if (index == 4) showPlaylists();
        else if (index == 5) { currentFolder = ""; showFolderBrowser(); }
        else if (index == 6) showNowPlaying();
        else if (index == 7) showSettings();
    }

    private static String shortText(String value, int max) {
        if (value == null) return "";
        if (value.length() <= max) return value;
        return value.substring(0, max - 1) + "...";
    }

    private class HomeCanvas extends Canvas {
        private int selected = 0;
        private final String[] labels = {
            "Поиск", "Онлайн-каталог", "Моя музыка", "Избранное",
            "Плейлисты", "Папки телефона", "Плеер", "Настройки"
        };
        private final String[] hints = {
            "Найти композицию", "Jamendo • слушать", "Файлы на телефоне", "Сохранённые треки",
            "Ваши подборки", "Локальная музыка", "Управление звуком", "Внешний вид и память"
        };
        private final String[] symbols = { "⌕", "♫", "▤", "♥", "≡", "▣", "▶", "⚙" };

        HomeCanvas() {
            setFullScreenMode(true);
            addCommand(OPEN);
            addCommand(new Command("Сейчас", Command.SCREEN, 2));
            setCommandListener(YandexMusicMIDlet.this);
        }

        protected void paint(Graphics g) {
            int w = getWidth(), h = getHeight();
            g.setColor(12, 14, 19); g.fillRect(0, 0, w, h);
            g.setColor(255, 91, 48); g.fillRect(0, 0, w, 3);

            g.setColor(255, 91, 48); g.fillRoundRect(12, 12, 34, 34, 10, 10);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_LARGE));
            g.drawString("♫", 21, 17, Graphics.LEFT | Graphics.TOP);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
            g.drawString("OPEN MUSIC", 55, 12, Graphics.LEFT | Graphics.TOP);
            g.setColor(159, 166, 180);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString("5730 EDITION  •  YOUR MUSIC", 55, 30, Graphics.LEFT | Graphics.TOP);

            int cardY = 55;
            g.setColor(30, 33, 42); g.fillRoundRect(12, cardY, w - 24, 67, 12, 12);
            g.setColor(255, 91, 48); g.fillRoundRect(20, cardY + 10, 45, 45, 9, 9);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_LARGE));
            g.drawString("♫", 33, cardY + 17, Graphics.LEFT | Graphics.TOP);
            g.setColor(255, 132, 91);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
            g.drawString("СЕЙЧАС ИГРАЕТ", 75, cardY + 8, Graphics.LEFT | Graphics.TOP);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
            g.drawString(shortText(currentTitle, 21), 75, cardY + 25, Graphics.LEFT | Graphics.TOP);
            g.setColor(178,184,196);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString(player == null ? "Выберите трек для старта" : (paused ? "На паузе" : "Играет сейчас"), 75, cardY + 45, Graphics.LEFT | Graphics.TOP);
            g.setColor(255, 91, 48);
            g.fillRoundRect(20, cardY + 61, (w - 40) * (player == null ? 0 : 1), 2, 2, 2);

            g.setColor(161,168,181);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
            g.drawString("БИБЛИОТЕКА", 14, 131, Graphics.LEFT | Graphics.TOP);
            int gap = 7, tileW = (w - 24 - gap) / 2, tileH = 38, startY = 148;
            for (int n = 0; n < labels.length; n++) {
                int col = n % 2, row = n / 2;
                int x = 12 + col * (tileW + gap), y = startY + row * (tileH + 6);
                if (n == selected) {
                    g.setColor(76, 39, 34); g.fillRoundRect(x, y, tileW, tileH, 8, 8);
                    g.setColor(255, 99, 60); g.drawRoundRect(x, y, tileW, tileH, 8, 8);
                } else {
                    g.setColor(29, 32, 40); g.fillRoundRect(x, y, tileW, tileH, 8, 8);
                }
                g.setColor(255, 119, 82);
                g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
                g.drawString(symbols[n], x + 7, y + 8, Graphics.LEFT | Graphics.TOP);
                g.setColor(255,255,255);
                g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
                g.drawString(shortText(labels[n], 17), x + 27, y + 5, Graphics.LEFT | Graphics.TOP);
                g.setColor(170,176,188);
                g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
                g.drawString(shortText(hints[n], 19), x + 27, y + 21, Graphics.LEFT | Graphics.TOP);
            }

            g.setColor(45,48,58); g.drawLine(12, h - 24, w - 12, h - 24);
            g.setColor(195,199,208);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString("← ↑ ↓ → навигация     OK выбрать", 12, h - 19, Graphics.LEFT | Graphics.TOP);
        }

        protected void keyPressed(int keyCode) {
            int action = getGameAction(keyCode);
            if (action == LEFT && selected % 2 == 1) selected--;
            else if (action == RIGHT && selected % 2 == 0) selected++;
            else if (action == UP && selected >= 2) selected -= 2;
            else if (action == DOWN && selected <= 5) selected += 2;
            else if (action == FIRE) { openHomeSelection(selected); return; }
            repaint();
        }
    }

        private void showLibrary() {
        trackList = makeTrackList("Моя музыка", library);
        trackList.addCommand(PLAY);
        trackList.addCommand(ADD_TO_LIST);
        trackList.addCommand(REMOVE);
        trackList.addCommand(BACK);
        trackList.setCommandListener(this);
        display.setCurrent(trackList);
    }

    private List makeTrackList(String title, Vector tracks) {
        List l = new List(title + " (" + tracks.size() + ")", List.IMPLICIT);
        for (int i = 0; i < tracks.size(); i++) l.append(titleFromUri((String)tracks.elementAt(i)), null);
        if (tracks.size() == 0) l.append("Список пуст", null);
        return l;
    }

    private void showFavorites() {
        favoritesList = makeTrackList("Избранное", favorites);
        favoritesList.addCommand(PLAY);
        favoritesList.addCommand(REMOVE);
        favoritesList.addCommand(CLEAR);
        favoritesList.addCommand(BACK);
        favoritesList.setCommandListener(this);
        display.setCurrent(favoritesList);
    }

    private void showPlaylists() {
        playlistsList = new List("Плейлисты", List.IMPLICIT);
        for (int i = 0; i < playlists.size(); i++) playlistsList.append((String)playlists.elementAt(i), null);
        if (playlists.size() == 0) playlistsList.append("Плейлистов пока нет", null);
        playlistsList.addCommand(NEW_LIST);
        playlistsList.addCommand(ADD_TO_LIST);
        playlistsList.addCommand(BACK);
        playlistsList.setCommandListener(this);
        display.setCurrent(playlistsList);
    }

    private void showFolderBrowser() {
        folderList = new List(currentFolder.length() == 0 ? "Память телефона" : currentFolder, List.IMPLICIT);
        Vector entries = new Vector();
        FileConnection dir = null;
        try {
            if (currentFolder.length() == 0) {
                Enumeration roots = FileSystemRegistry.listRoots();
                while (roots.hasMoreElements()) {
                    String root = (String)roots.nextElement();
                    String uri = rootUri(root);
                    entries.addElement(uri);
                    folderList.append(root, null);
                }
            } else {
                dir = (FileConnection)Connector.open(currentFolder, Connector.READ);
                if (!dir.exists() || !dir.isDirectory()) {
                    throw new IOException("Путь не является доступной папкой: " + currentFolder);
                }
                Enumeration names = dir.list("*", true);
                while (names.hasMoreElements()) {
                    String name = (String)names.nextElement();
                    String uri = childUri(currentFolder, name);
                    entries.addElement(uri);
                    folderList.append(name, null);
                }
                entries.insertElementAt("..", 0);
                folderList.insert(0, "..", null);
            }
        } catch (Exception e) {
            folderList.append("Ошибка чтения: " + shortText(e.toString(), 28), null);
            alert("Доступ к файлам", e.toString() + "\nПроверьте разрешение чтения файлов и доступ к карте памяти.");
        } finally {
            try { if (dir != null) dir.close(); } catch (Exception ignored) { }
        }
        folderEntries = entries;
        folderList.addCommand(ADD);
        folderList.addCommand(SCAN_FOLDER);
        folderList.addCommand(SCAN);
        folderList.addCommand(BACK);
        folderList.setCommandListener(this);
        display.setCurrent(folderList);
    }

    /** Create an RFC-2396-safe JSR-75 URL from a storage root. */
    private String rootUri(String root) {
        if (root == null) root = "";
        String uri = root.startsWith("file:") ? root : "file:///" + encodeFilePath(root);
        if (!uri.endsWith("/")) uri += "/";
        return uri;
    }

    /** Build a child URL from the unescaped name returned by FileConnection.list(). */
    private String childUri(String parent, String entryName) {
        boolean directory = entryName != null && entryName.endsWith("/");
        String name = entryName == null ? "" : entryName;
        if (directory && name.length() > 0) name = name.substring(0, name.length() - 1);
        String uri = parent + encodeFilePath(name);
        return directory ? uri + "/" : uri;
    }

    /** Encode a path component while preserving URI path separators and drive colon. */
    private String encodeFilePath(String value) {
        StringBuffer out = new StringBuffer();
        byte[] bytes;
        try { bytes = value.getBytes("UTF-8"); }
        catch (Exception e) { bytes = value.getBytes(); }
        final String hex = "0123456789ABCDEF";
        for (int i = 0; i < bytes.length; i++) {
            int c = bytes[i] & 255;
            boolean safe = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') ||
                (c >= '0' && c <= '9') || c == '-' || c == '_' || c == '.' ||
                c == '~' || c == '!' || c == '

    private Vector folderEntries = new Vector();

    private void openFolderSelection() {
        int n = folderList.getSelectedIndex();
        if (n < 0 || n >= folderEntries.size()) return;
        String uri = (String)folderEntries.elementAt(n);
        if (uri.equals("..")) {
            int p = currentFolder.lastIndexOf('/', currentFolder.length() - 2);
            if (p >= 0) currentFolder = currentFolder.substring(0, p + 1);
            else currentFolder = "";
            showFolderBrowser();
            return;
        }
        try {
            FileConnection fc = (FileConnection)Connector.open(uri, Connector.READ);
            boolean dir = fc.isDirectory() || uri.endsWith("/");
            String fileName = fc.getName();
            boolean audioFile = isAudio(uri) || isAudio(fileName);
            fc.close();

            // JSR-75 providers differ: some require a trailing slash when
            // opening a directory returned by FileConnection.list().
            if (!dir && !uri.endsWith("/")) {
                FileConnection directoryProbe = null;
                try {
                    directoryProbe = (FileConnection)Connector.open(uri + "/", Connector.READ);
                    dir = directoryProbe.exists() && directoryProbe.isDirectory();
                } catch (Exception ignored) {
                } finally {
                    try { if (directoryProbe != null) directoryProbe.close(); } catch (Exception ignored) { }
                }
            }

            if (dir) {
                currentFolder = uri;
                if (!currentFolder.endsWith("/")) currentFolder += "/";
                showFolderBrowser();
            } else if (audioFile) {
                addLibrary(uri);
                alert("Моя музыка", "Добавлено: " + titleFromUri(uri));
            } else {
                alert("Файл", "Этот тип файла не распознан как аудио.");
            }
        } catch (Exception e) { alert("Ошибка файла", e.toString()); }
    }

    private void addLibrary(String uri) {
        if (!library.contains(uri)) {
            library.addElement(uri);
            saveVector(LIBRARY_STORE, library);
        }
    }

    /** Scan every storage root. */
    private void scanLocalMusic() {
        startLocalScan(null, true);
    }

    /** Scan only the folder currently open in the folder browser. */
    private void scanCurrentFolder() {
        String target = currentFolder;
        if (target == null || target.length() == 0) {
            int n = folderList == null ? -1 : folderList.getSelectedIndex();
            if (n < 0 || n >= folderEntries.size()) {
                alert("Сканирование папки", "Откройте нужную папку или выберите карту памяти.");
                return;
            }
            String selected = (String)folderEntries.elementAt(n);
            if ("..".equals(selected)) {
                alert("Сканирование папки", "Сначала откройте нужную папку.");
                return;
            }
            target = selected;
        }
        if (!target.endsWith("/")) target += "/";
        startLocalScan(target, false);
    }

    private static final int MAX_SCAN_ENTRIES = 50000;
    private static final int MAX_SCAN_DEPTH = 24;

    private void startLocalScan(final String target, final boolean allRoots) {
        final String title = allRoots ? "Сканируем всю память..." : "Сканируем выбранную папку...";
        final Alert progress = new Alert("Моя музыка", title, null, AlertType.INFO);
        progress.setTimeout(Alert.FOREVER);
        display.setCurrent(progress);
        Thread scanner = new Thread(new Runnable() {
            public void run() {
                final int[] counts = new int[] { 0, 0, 0, 0, 0 };
                try {
                    if (allRoots) {
                        Enumeration roots = FileSystemRegistry.listRoots();
                        while (roots.hasMoreElements() && counts[2] < MAX_SCAN_ENTRIES) {
                            String root = (String)roots.nextElement();
                            scanMusicDirectory(rootUri(root), 0, counts);
                        }
                    } else {
                        scanMusicDirectory(target, 0, counts);
                    }
                } catch (final Exception error) {
                    display.callSerially(new Runnable() {
                        public void run() {
                            alert("Сканирование", "Не удалось начать чтение памяти: " + error.toString());
                        }
                    });
                    return;
                }
                display.callSerially(new Runnable() {
                    public void run() {
                        saveVector(LIBRARY_STORE, library);
                        String report = "Найдено аудиофайлов: " + counts[0] +
                            "\nНовых добавлено: " + counts[1] +
                            "\nВсего в «Моей музыке»: " + library.size();
                        if (counts[3] > 0) report += "\nНедоступных папок: " + counts[3];
                        if (counts[4] > 0 || counts[2] >= MAX_SCAN_ENTRIES)
                            report += "\nДостигнут предел обхода. Повторите сканирование нужной папки отдельно.";
                        if (counts[0] == 0 && counts[3] > 0)
                            report += "\nПроверьте разрешение чтения файлов в настройках приложения.";
                        alert("Сканирование завершено", report);
                        showLibrary();
                    }
                });
            }
        });
        scanner.start();
    }

    private void scanMusicDirectory(String uri, int depth, int[] counts) {
        if (depth > MAX_SCAN_DEPTH) {
            counts[3]++;
            return;
        }
        if (counts[2] >= MAX_SCAN_ENTRIES) {
            counts[4] = 1;
            return;
        }

        FileConnection directory = null;
        Vector children = new Vector();
        try {
            directory = (FileConnection)Connector.open(uri, Connector.READ);
            if (!directory.exists() || !directory.isDirectory()) {
                counts[3]++;
                return;
            }

            // JSR-75 list("*", true) includes hidden entries; plain list()
            // deliberately omits them. Folder names are returned with "/".
            Enumeration names = directory.list("*", true);
            while (names.hasMoreElements() && counts[2] < MAX_SCAN_ENTRIES) {
                String name = (String)names.nextElement();
                if (name == null || name.length() == 0) continue;
                counts[2]++;
                String child = childUri(uri, name);

                if (name.endsWith("/")) {
                    children.addElement(child);
                } else if (isAudio(name)) {
                    counts[0]++;
                    if (!library.contains(child)) {
                        library.addElement(child);
                        counts[1]++;
                    }
                }
            }
            if (counts[2] >= MAX_SCAN_ENTRIES) counts[4] = 1;
        } catch (Exception ignored) {
            // Count inaccessible folders rather than silently reporting zero tracks.
            counts[3]++;
        } finally {
            try { if (directory != null) directory.close(); } catch (Exception ignored) { }
        }

        for (int i = 0; i < children.size() && counts[2] < MAX_SCAN_ENTRIES; i++) {
            scanMusicDirectory((String)children.elementAt(i), depth + 1, counts);
        }
    }

    private void playFrom(Vector source, int index) {
        if (index < 0 || index >= source.size()) return;
        queue = new Vector();
        queueTitles = new Vector();
        for (int i = 0; i < source.size(); i++) { queue.addElement(source.elementAt(i)); queueTitles.addElement(titleFromUri((String)source.elementAt(i))); }
        queueIndex = index;
        playCurrent();
    }

    private void playCurrent() {
        if (queueIndex < 0 || queueIndex >= queue.size()) return;
        currentUrl = (String)queue.elementAt(queueIndex);
        currentTitle = (queueIndex < queueTitles.size()) ? (String)queueTitles.elementAt(queueIndex) : titleFromUri(currentUrl);
        stopPlayer();
        try {
            if (currentUrl.startsWith("file:///")) {
                activeFile = (FileConnection)Connector.open(currentUrl, Connector.READ);
                activeStream = activeFile.openInputStream();
                player = Manager.createPlayer(activeStream, contentType(currentUrl));
            } else if (currentUrl.indexOf("jamendo.com") >= 0) {
                player = createJamendoStreamPlayer(currentUrl);
            } else {
                player = Manager.createPlayer(currentUrl);
            }
            player.addPlayerListener(this);
            player.realize();
            player.prefetch();
            volume = (VolumeControl)player.getControl("VolumeControl");
            volumeUnavailable = (volume == null);
            if (volume != null) volume.setLevel(75);
            duration = player.getDuration();
            player.start();
            paused = false;
            showNowPlaying();
        } catch (Exception e) {
            stopPlayer();
            alert("Не удалось воспроизвести", e.toString() + "\nФормат может не поддерживаться телефоном.");
        }
    }

    /**
     * Resolve Jamendo HTTPS/CDN redirects through JSR-118, then pass an
     * explicitly typed MP3 stream to MMAPI.
     */
    /**
     * Resolve Jamendo redirects. Prefer a URL locator because some older
     * Nokia MMAPI implementations cannot create a player from a network
     * InputStream even when the stream itself is valid MP3.
     */
    private Player createJamendoStreamPlayer(String url) throws Exception {
        String target = url;
        for (int attempt = 0; attempt < 6; attempt++) {
            HttpConnection connection = (HttpConnection)Connector.open(target, Connector.READ, true);
            connection.setRequestMethod(HttpConnection.GET);
            connection.setRequestProperty("User-Agent", "OpenMusicPlayer5730/0.5");
            connection.setRequestProperty("Accept", "audio/mpeg,audio/*,*/*");
            int status = connection.getResponseCode();

            if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                String location = connection.getHeaderField("Location");
                connection.close();
                if (location == null || location.length() == 0) {
                    throw new IOException("Jamendo: перенаправление без адреса.");
                }
                if (location.startsWith("//")) {
                    int schemeEnd = target.indexOf(':');
                    target = (schemeEnd > 0 ? target.substring(0, schemeEnd) : "https") + ":" + location;
                } else if (location.startsWith("/")) {
                    int schemeEnd = target.indexOf("://");
                    int hostEnd = target.indexOf('/', schemeEnd + 3);
                    String origin = hostEnd < 0 ? target : target.substring(0, hostEnd);
                    target = origin + location;
                } else {
                    target = location;
                }
                continue;
            }

            if (status != 200 && status != 206) {
                connection.close();
                throw new IOException("Jamendo HTTP " + status);
            }

            String mime = connection.getHeaderField("Content-Type");
            if (mime != null && mime.toLowerCase().indexOf("text/html") >= 0) {
                connection.close();
                throw new IOException("Jamendo вернул веб-страницу вместо MP3.");
            }

            try {
                Player directPlayer = Manager.createPlayer(target);
                connection.close();
                return directPlayer;
            } catch (Exception directError) {
                activeHttp = connection;
                activeStream = connection.openInputStream();
                try {
                    return Manager.createPlayer(activeStream, "audio/mpeg");
                } catch (Exception streamError) {
                    try { activeStream.close(); } catch (Exception ignored) { }
                    try { connection.close(); } catch (Exception ignored) { }
                    activeStream = null;
                    activeHttp = null;
                    throw new IOException("MMAPI не принял поток Jamendo. URL-плеер: " +
                        directError.toString() + "; поток: " + streamError.toString());
                }
            }
        }
        throw new IOException("Слишком много перенаправлений Jamendo.");
    }

    private void showNowPlaying() {
        if (playerCanvas == null) playerCanvas = new PlayerCanvas();
        display.setCurrent(playerCanvas);
        playerCanvas.repaint();
    }

    private void seekBy(long delta) {
        if (player == null) { alert("Перемотка", "Сначала запустите трек."); return; }
        try {
            long current = player.getMediaTime();
            long target = current + delta * 1000000L;
            if (target < 0) target = 0;
            if (duration > 0 && target > duration) target = duration;
            long actual = player.setMediaTime(target);
            if (actual < 0) throw new Exception("Перемотка не поддерживается этим потоком");
        } catch (Exception e) {
            alert("Перемотка недоступна", "Этот аудиопоток или плеер телефона не поддерживает перемотку.");
        }
        if (playerCanvas != null) playerCanvas.repaint();
    }

    private void changeVolume(int delta) {
        if (volume == null) { volumeUnavailable = true; if (playerCanvas != null) playerCanvas.repaint(); return; }
        int level = volume.getLevel() + delta;
        if (level < 0) level = 0;
        if (level > 100) level = 100;
        volume.setLevel(level);
        if (playerCanvas != null) playerCanvas.repaint();
    }

    private class PlayerCanvas extends Canvas {
        PlayerCanvas() {
            setFullScreenMode(true);
            addCommand(PREV); addCommand(NEXT); addCommand(PLAY);
            addCommand(STOP); addCommand(FAVORITE); addCommand(BACK);
            setCommandListener(YandexMusicMIDlet.this);
        }
        protected void paint(Graphics g) {
            int w = getWidth(), h = getHeight();
            g.setColor(15,16,21); g.fillRect(0,0,w,h);
            g.setColor(255,91,48); g.fillRect(0,0,w,4);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_LARGE));
            g.drawString("СЕЙЧАС ИГРАЕТ",12,18,Graphics.LEFT|Graphics.TOP);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_MEDIUM));
            g.drawString(shortText(currentTitle,25),12,66,Graphics.LEFT|Graphics.TOP);
            g.setColor(170,176,188);
            g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_PLAIN,Font.SIZE_SMALL));
            g.drawString(player == null ? "Остановлено" : (paused ? "Пауза" : "Воспроизведение"),12,92,Graphics.LEFT|Graphics.TOP);
            long pos = 0;
            if (player != null) try { pos = player.getMediaTime(); } catch(Exception ignored) {}
            g.setColor(54,57,67); g.fillRoundRect(12,132,w-24,7,5,5);
            if (duration > 0) {
                int pw = (int)(((long)(w-24) * pos) / duration);
                if (pw < 0) pw = 0; if (pw > w-24) pw = w-24;
                g.setColor(255,91,48); g.fillRoundRect(12,132,pw,7,5,5);
            }
            g.setColor(210,213,220);
            g.drawString(timeText(pos)+" / "+timeText(duration),12,145,Graphics.LEFT|Graphics.TOP);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_MEDIUM));
            g.drawString("◀     "+(paused ? "▶" : "Ⅱ")+"     ▶",w/2,190,Graphics.HCENTER|Graphics.TOP);
            g.setColor(175,181,192);
            g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_PLAIN,Font.SIZE_SMALL));
            g.drawString("← / →  предыдущий / следующий",12,225,Graphics.LEFT|Graphics.TOP);
            g.drawString("4 / 6  перемотка на 10 сек",12,241,Graphics.LEFT|Graphics.TOP);
            g.drawString(volume == null ? "Боковые клавиши телефона — звук" : "↑ / ↓  громкость     5  стоп",12,257,Graphics.LEFT|Graphics.TOP);
            g.drawString("OK  пауза / продолжить",12,273,Graphics.LEFT|Graphics.TOP);
            g.setColor(255,120,88);
            g.drawString("Громкость: "+(volume == null ? "клавишами телефона" : volume.getLevel()+"%"),12,h-25,Graphics.LEFT|Graphics.TOP);
        }
        protected void keyPressed(int keyCode) {
            int action = getGameAction(keyCode);
            if (action == LEFT) previousTrack();
            else if (action == RIGHT) nextTrack();
            else if (action == UP) changeVolume(5);
            else if (action == DOWN) changeVolume(-5);
            else if (action == FIRE) togglePause();
            else if (keyCode == KEY_NUM4) seekBy(-10);
            else if (keyCode == KEY_NUM6) seekBy(10);
            else if (keyCode == KEY_NUM5) { stopPlayer(); repaint(); }
            repaint();
        }
    }

    private void togglePause() {
        if (player == null) { if (queue.size() > 0) playCurrent(); return; }
        try {
            if (paused) { player.start(); paused = false; }
            else { player.stop(); paused = true; }
            showNowPlaying();
        } catch (Exception e) { alert("Плеер", e.toString()); }
    }

    private void stopPlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception e) { }
            try { player.deallocate(); } catch (Exception e) { }
            try { player.close(); } catch (Exception e) { }
            player = null;
        }
        try { if (activeStream != null) activeStream.close(); } catch (Exception e) { }
        try { if (activeFile != null) activeFile.close(); } catch (Exception e) { }
        try { if (activeHttp != null) activeHttp.close(); } catch (Exception e) { }
        activeStream = null; activeFile = null; activeHttp = null; volume = null; volumeUnavailable = false;
        paused = false;
    }

    private void nextTrack() {
        if (queue.size() == 0) return;
        if (shuffle && queue.size() > 1) {
            int next = queueIndex;
            while (next == queueIndex) next = Math.abs((int)(System.currentTimeMillis() % queue.size()));
            queueIndex = next;
        } else if (queueIndex + 1 < queue.size()) queueIndex++;
        else if (repeat) queueIndex = 0;
        else { stopPlayer(); showHome(); return; }
        playCurrent();
    }

    private void previousTrack() {
        if (queue.size() == 0) return;
        if (queueIndex > 0) queueIndex--;
        else if (repeat) queueIndex = queue.size() - 1;
        playCurrent();
    }

    public void playerUpdate(Player p, String event, Object data) {
        if (PlayerListener.END_OF_MEDIA.equals(event)) nextTrack();
        else if (PlayerListener.ERROR.equals(event)) alert("Ошибка воспроизведения", String.valueOf(data));
    }

    private void addCurrentToFavorites() {
        if (currentUrl.length() == 0) return;
        if (!favorites.contains(currentUrl)) {
            favorites.addElement(currentUrl);
            saveVector(FAVORITES_STORE, favorites);
        }
        alert("Избранное", "Добавлено в избранное.");
    }

    private void removeSelected(Vector source, List list, String store) {
        int n = list.getSelectedIndex();
        if (n >= 0 && n < source.size()) {
            source.removeElementAt(n);
            saveVector(store, source);
            if (store.equals(LIBRARY_STORE)) showLibrary(); else showFavorites();
        }
    }

    private void createPlaylist() {
        final TextBox box = new TextBox("Новый плейлист", "", 32, TextField.ANY);
        box.addCommand(SAVE); box.addCommand(BACK);
        box.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showPlaylists();
                else {
                    String name = box.getString().trim();
                    if (name.length() > 0 && !playlists.contains(name)) {
                        playlists.addElement(name);
                        saveVector(PLAYLIST_STORE, playlists);
                    }
                    showPlaylists();
                }
            }
        });
        display.setCurrent(box);
    }

    private void addCurrentToPlaylist() {
        if (currentUrl.length() == 0) { alert("Плейлист", "Сначала запустите композицию."); return; }
        if (playlists.size() == 0) { createPlaylist(); return; }
        List l = new List("Добавить в плейлист", List.IMPLICIT);
        for (int i = 0; i < playlists.size(); i++) l.append((String)playlists.elementAt(i), null);
        l.addCommand(BACK);
        l.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showPlaylists();
                else if (c == List.SELECT_COMMAND) {
                    int n = ((List)d).getSelectedIndex();
                    if (n >= 0) {
                        String key = "YM_PL_" + safeName((String)playlists.elementAt(n));
                        Vector v = loadVector(key);
                        if (!v.contains(currentUrl)) v.addElement(currentUrl);
                        saveVector(key, v);
                        alert("Плейлист", "Композиция добавлена.");
                    }
                }
            }
        });
        display.setCurrent(l);
    }

    private void openPlaylist(int index) {
        if (index < 0 || index >= playlists.size()) return;
        String key = "YM_PL_" + safeName((String)playlists.elementAt(index));
        final String playlistName = (String)playlists.elementAt(index);
        final Vector playlistTracks = loadVector(key);
        List l = makeTrackList(playlistName, playlistTracks);
        l.addCommand(PLAY); l.addCommand(BACK);
        l.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showPlaylists();
                else if (c == PLAY || c == List.SELECT_COMMAND) {
                    playFrom(playlistTracks, ((List)d).getSelectedIndex());
                }
            }
        });
        display.setCurrent(l);
    }

    private void showCatalogMenu() {
        if (jamendoClientId.length() == 0) {
            alert("Jamendo API", "Сначала укажите Client ID в настройках.");
            showJamendoConfig();
            return;
        }
        catalogMenu = new List("Каталог Jamendo", List.IMPLICIT);
        catalogMenu.append("Рекомендации Jamendo", null);
        catalogMenu.append("Популярное на Jamendo", null);
        catalogMenu.append("Новые композиции", null);
        catalogMenu.append("Рок", null);
        catalogMenu.append("Электронная музыка", null);
        catalogMenu.append("Джаз", null);
        catalogMenu.append("Классика", null);
        catalogMenu.append("Хип-хоп", null);
        catalogMenu.append("Релакс", null);
        catalogMenu.append("Поиск по названию", null);
        catalogMenu.addCommand(BACK);
        catalogMenu.setCommandListener(this);
        display.setCurrent(catalogMenu);
    }

    private void showSearch() {
        final TextBox box = new TextBox("Поиск треков Jamendo", "", 100, TextField.ANY);
        box.addCommand(SEARCH); box.addCommand(BACK);
        box.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) { showCatalogMenu(); return; }
                final String query = box.getString().trim();
                if (query.length() == 0) { alert("Поиск", "Введите название композиции."); return; }
                beginJamendoLoad("search", query, "", true);
            }
        });
        display.setCurrent(box);
    }

    private void beginJamendoLoad(final String mode, final String query, final String genre, final boolean reset) {
        if (jamendoClientId.length() == 0) {
            alert("Jamendo API", "Сначала укажите Client ID в настройках.");
            showJamendoConfig();
            return;
        }
        if (reset) {
            jamendoMode = mode;
            jamendoQuery = query;
            jamendoGenre = genre;
            jamendoOffset = 0;
            jamendoHasMore = false;
            jamendoCatalogTitle = mode.equals("recommend") ? "Рекомендации Jamendo" :
                (mode.equals("popular") ? "Популярное на Jamendo" :
                (mode.equals("new") ? "Новинки" :
                (mode.equals("genre") ? "Жанр: " + genre : "Поиск: " + query)));
            jamendoUrls = new Vector();
            jamendoTitles = new Vector();
            jamendoLicenses = new Vector();
            jamendoArtists = new Vector();
            jamendoCoverUrls = new Vector();
            jamendoCovers = new Vector();
        }
        Alert wait = new Alert("Jamendo", "Загружаем список треков...", null, AlertType.INFO);
        wait.setTimeout(Alert.FOREVER);
        display.setCurrent(wait);
        Thread worker = new Thread(new Runnable() {
            public void run() {
                try {
                    requestJamendoPage();
                    display.callSerially(new Runnable() {
                        public void run() { showJamendoResults(); }
                    });
                } catch (final Exception error) {
                    display.callSerially(new Runnable() {
                        public void run() { alert("Ошибка Jamendo", error.toString()); }
                    });
                }
            }
        });
        worker.start();
    }

    private void showJamendoConfig() {
        final TextBox box = new TextBox("Jamendo Client ID", jamendoClientId, 80, TextField.ANY);
        box.addCommand(SAVE); box.addCommand(BACK);
        box.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) { showHome(); return; }
                jamendoClientId = box.getString().trim();
                saveConfig();
                alert("Jamendo", jamendoClientId.length() == 0 ? "Client ID очищен." : "Client ID сохранён.");
                showHome();
            }
        });
        display.setCurrent(box);
    }

    private void requestJamendoPage() throws Exception {
        String request;
        request = "https://api.jamendo.com/v3.0/tracks/?client_id=" + encode(jamendoClientId) +
            "&format=json&limit=30&offset=" + jamendoOffset +
            "&audioformat=mp31&include=licenses&type=single+albumtrack";
        if (jamendoMode.equals("popular")) request += "&order=popularity_total_desc&groupby=artist_id";
        else if (jamendoMode.equals("recommend")) request += "&featured=1&boost=popularity_month&groupby=artist_id";
        else if (jamendoMode.equals("new")) request += "&order=releasedate_desc";
        else if (jamendoMode.equals("genre")) request += "&featured=1&tags=" + encode(jamendoGenre);
        else if (jamendoMode.equals("search")) request += "&namesearch=" + encode(jamendoQuery);

        HttpConnection connection = null;
        InputStream input = null;
        try {
            connection = (HttpConnection)Connector.open(request, Connector.READ, true);
            connection.setRequestMethod(HttpConnection.GET);
            connection.setRequestProperty("Accept", "application/json");
            int status = connection.getResponseCode();
            if (status != 200) throw new IOException("HTTP " + status);
            input = connection.openInputStream();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[512];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            String json = new String(output.toByteArray(), "UTF-8");
            int headersStart = json.indexOf("\"headers\"");
            int headersOpen = headersStart < 0 ? -1 : json.indexOf('{', headersStart);
            int headersClose = headersOpen < 0 ? -1 : findJsonObjectEnd(json, headersOpen);
            if (headersClose < 0) throw new IOException("Некорректный ответ Jamendo API.");
            String headers = json.substring(headersOpen, headersClose + 1);
            String apiStatus = jsonField(headers, "status");
            if (!"success".equals(apiStatus)) {
                String apiError = jsonField(headers, "error_message");
                if (apiError.length() == 0) apiError = "неизвестная ошибка API";
                throw new IOException("Jamendo: " + apiError);
            }
            int before = jamendoUrls.size();
            parseJamendoResults(json);
            int added = jamendoUrls.size() - before;
            jamendoHasMore = added == 30;
            jamendoOffset += added;
            if (jamendoUrls.size() == 0) throw new IOException("В этом разделе пока нет треков.");
        } finally {
            try { if (input != null) input.close(); } catch (Exception ignored) { }
            try { if (connection != null) connection.close(); } catch (Exception ignored) { }
        }
    }

    private void parseJamendoResults(String json) {
        int position = json.indexOf("results");
        if (position < 0) return;
        position = json.indexOf('[', position);
        if (position < 0) return;
        while (position < json.length()) {
            int open = json.indexOf('{', position);
            if (open < 0) break;
            int close = findJsonObjectEnd(json, open);
            if (close < 0) break;
            String object = json.substring(open, close + 1);
            String audio = jsonField(object, "audio");
            String title = jsonField(object, "name");
            String artist = jsonField(object, "artist_name");
            String cover = jsonField(object, "album_image");
            String license = jsonField(object, "license_ccurl");
            if (audio.length() > 0) {
                jamendoUrls.addElement(audio);
                jamendoTitles.addElement(title);
                jamendoArtists.addElement(artist);
                jamendoCoverUrls.addElement(cover);
                jamendoCovers.addElement(null);
                jamendoLicenses.addElement(license);
            }
            position = close + 1;
            int comma = json.indexOf(',', position);
            int arrayEnd = json.indexOf(']', position);
            if (arrayEnd >= 0 && (comma < 0 || arrayEnd < comma)) break;
            if (comma < 0) break;
            position = comma + 1;
        }
    }

    private int findJsonObjectEnd(String json, int start) {
        int depth = 0;
        boolean quoted = false;
        boolean escaped = false;
        for (int i = start; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (quoted) {
                if (escaped) escaped = false;
                else if (ch == (char)92) escaped = true;
                else if (ch == (char)34) quoted = false;
            } else {
                if (ch == (char)34) quoted = true;
                else if (ch == '{') depth++;
                else if (ch == '}') {
                    depth--;
                    if (depth == 0) return i;
                }
            }
        }
        return -1;
    }

    private String jsonField(String object, String field) {
        String key = ((char)34) + field + ((char)34);
        int position = object.indexOf(key);
        if (position < 0) return "";
        position = object.indexOf(':', position + key.length());
        if (position < 0) return "";
        position++;
        while (position < object.length() && object.charAt(position) <= ' ') position++;
        if (position >= object.length() || object.charAt(position) != (char)34) return "";
        position++;
        StringBuffer value = new StringBuffer();
        boolean escaped = false;
        for (int i = position; i < object.length(); i++) {
            char ch = object.charAt(i);
            if (escaped) {
                if (ch == 'n' || ch == 'r' || ch == 't') value.append(' ');
                else if (ch == 'u' && i + 4 < object.length()) {
                    try { value.append((char)Integer.parseInt(object.substring(i + 1, i + 5), 16)); i += 4; }
                    catch (Exception ignored) { }
                } else value.append(ch);
                escaped = false;
            } else if (ch == (char)92) escaped = true;
            else if (ch == (char)34) break;
            else value.append(ch);
        }
        return value.toString();
    }

    private String jamendoDisplayTitle(int index) {
        if (index < 0 || index >= jamendoTitles.size()) return "";
        String artist = index < jamendoArtists.size() ? (String)jamendoArtists.elementAt(index) : "";
        String title = (String)jamendoTitles.elementAt(index);
        return artist.length() == 0 ? title : artist + " - " + title;
    }

    private void showJamendoResults() {
        jamendoCanvas = new JamendoCanvas();
        display.setCurrent(jamendoCanvas);
        jamendoCanvas.repaint();
        if (jamendoTitles.size() > 0) loadJamendoCover(0);
    }

    private void loadJamendoCover(final int index) {
        if (index < 0 || index >= jamendoCoverUrls.size()) return;
        if (jamendoCovers.elementAt(index) != null) return;
        final String url = (String)jamendoCoverUrls.elementAt(index);
        if (url == null || url.length() == 0) return;
        jamendoCovers.setElementAt("LOADING", index);
        Thread loader = new Thread(new Runnable() {
            public void run() {
                try {
                    Image cover = Image.createImage(url);
                    jamendoCovers.setElementAt(cover, index);
                } catch (Exception ignored) {
                    jamendoCovers.setElementAt(null, index);
                }
                if (jamendoCanvas != null) display.callSerially(new Runnable() {
                    public void run() { if (jamendoCanvas != null) jamendoCanvas.repaint(); }
                });
            }
        });
        loader.start();
    }

    private void playJamendoTrack(int index) {
        if (index < 0 || index >= jamendoUrls.size()) return;
        queue = new Vector();
        queueTitles = new Vector();
        for (int i = 0; i < jamendoUrls.size(); i++) {
            queue.addElement(jamendoUrls.elementAt(i));
            queueTitles.addElement(jamendoDisplayTitle(i));
        }
        queueIndex = index;
        currentTitle = jamendoDisplayTitle(index);
        // Keep license metadata in jamendoLicenses; never let a license popup cover playback status.
        playCurrent();
    }

    private class JamendoCanvas extends Canvas {
        private int selected = 0;
        private int top = 0;
        JamendoCanvas() {
            setFullScreenMode(true);
            addCommand(PLAY);
            addCommand(FAVORITE);
            if (jamendoHasMore) addCommand(MORE);
            addCommand(BACK);
            setCommandListener(YandexMusicMIDlet.this);
        }
        protected void paint(Graphics g) {
            int w = getWidth(), h = getHeight();
            g.setColor(15, 16, 21); g.fillRect(0, 0, w, h);
            g.setColor(255, 91, 48); g.fillRect(0, 0, w, 3);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
            g.drawString(shortText(jamendoCatalogTitle, 27), 10, 9, Graphics.LEFT | Graphics.TOP);
            g.setColor(160,165,177);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString(jamendoTitles.size() + " треков  •  Jamendo", 10, 29, Graphics.LEFT | Graphics.TOP);
            int rowH = 57;
            int listBottom = h - 58;
            int visible = (listBottom - 48) / rowH;
            if (visible < 1) visible = 1;
            if (selected < top) top = selected;
            if (selected >= top + visible) top = selected - visible + 1;
            for (int n = top; n < jamendoTitles.size() && n < top + visible; n++) {
                int y = 46 + (n - top) * rowH;
                if (n == selected) { g.setColor(54, 35, 32); g.fillRoundRect(7, y, w - 14, 52, 8, 8); }
                else { g.setColor(31, 34, 42); g.fillRoundRect(7, y, w - 14, 52, 8, 8); }
                Image cover = jamendoCovers.elementAt(n) instanceof Image ? (Image)jamendoCovers.elementAt(n) : null;
                if (cover != null) g.drawImage(cover, 12, y + 4, Graphics.LEFT | Graphics.TOP);
                else {
                    g.setColor(cover == null ? 76 : 90, 43, 38);
                    g.fillRoundRect(12, y + 4, 44, 44, 6, 6);
                    g.setColor(255, 190, 160);
                    g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_LARGE));
                    g.drawString("♫", 25, y + 12, Graphics.LEFT | Graphics.TOP);
                }
                String title = (String)jamendoTitles.elementAt(n);
                String artist = (String)jamendoArtists.elementAt(n);
                g.setColor(255,255,255);
                g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
                g.drawString(shortText(title, 23), 64, y + 9, Graphics.LEFT | Graphics.TOP);
                g.setColor(174,180,191);
                g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
                g.drawString(shortText(artist, 25), 64, y + 27, Graphics.LEFT | Graphics.TOP);
                g.setColor(255,130,94);
                g.drawString(n == selected ? "▶" : "♫", 64, y + 39, Graphics.LEFT | Graphics.TOP);
            }
            int barY = h - 53;
            g.setColor(42, 44, 53); g.fillRect(0, barY, w, 53);
            g.setColor(255, 94, 52); g.fillRect(0, barY, w, 2);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
            g.drawString("СЕЙЧАС ИГРАЕТ", 9, barY + 6, Graphics.LEFT | Graphics.TOP);
            g.drawString(shortText(currentTitle, 26), 9, barY + 20, Graphics.LEFT | Graphics.TOP);
            g.setColor(180,185,196);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString(player == null ? "Выберите трек" : (paused ? "Пауза" : "♫ Воспроизведение"), 9, barY + 36, Graphics.LEFT | Graphics.TOP);
            g.drawString("↑↓ выбор   OK играть", 112, barY + 36, Graphics.LEFT | Graphics.TOP);
        }
        protected void keyPressed(int keyCode) {
            int action = getGameAction(keyCode);
            if (action == UP && selected > 0) { selected--; loadJamendoCover(selected); }
            else if (action == DOWN && selected + 1 < jamendoTitles.size()) { selected++; loadJamendoCover(selected); }
            else if (action == FIRE) { playJamendoTrack(selected); return; }
            repaint();
        }
    }

    private void showUrlEntry() {
        final Form f = new Form("Открыть аудиопоток");
        urlField = new TextField("HTTP/HTTPS URL:", "", 220, TextField.URL);
        f.append(urlField);
        f.append("Можно открыть прямой аудиофайл или поток, доступный телефону.");
        f.addCommand(PLAY); f.addCommand(BACK);
        f.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showHome();
                else {
                    String url = urlField.getString().trim();
                    if (url.length() > 0) {
                        queue = new Vector(); queue.addElement(url); queueIndex = 0; playCurrent();
                    }
                }
            }
        });
        display.setCurrent(f);
    }

    private void showSettings() {
        Form f = new Form("Настройки");
        f.append("Повтор: " + (repeat ? "включён" : "выключен"));
        f.append("Случайный порядок: " + (shuffle ? "включён" : "выключен"));
        f.append("Библиотека и избранное сохраняются в памяти телефона (RMS).");
        f.append("Доступ к папкам требует JSR-75 и разрешения телефона.");
        f.addCommand(new Command("Повтор", Command.SCREEN, 1));
        f.addCommand(new Command("Случайно", Command.SCREEN, 2));
        f.addCommand(CLEAR); f.addCommand(BACK);
        f.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showHome();
                else if (c.getLabel().equals("Повтор")) { repeat = !repeat; showSettings(); }
                else if (c.getLabel().equals("Случайно")) { shuffle = !shuffle; showSettings(); }
                else if (c == CLEAR) { library.removeAllElements(); favorites.removeAllElements(); saveData(); alert("Память", "Локальные списки очищены."); }
            }
        });
        display.setCurrent(f);
    }

    private void loadConfig() {
        try {
            RecordStore store = RecordStore.openRecordStore(CONFIG_STORE, false);
            if (store.getNumRecords() > 0) jamendoClientId = new String(store.getRecord(1), "UTF-8");
            store.closeRecordStore();
        } catch (Exception ignored) { }
    }

    private void saveConfig() {
        try {
            try { RecordStore.deleteRecordStore(CONFIG_STORE); } catch (Exception ignored) { }
            RecordStore store = RecordStore.openRecordStore(CONFIG_STORE, true);
            byte[] data = jamendoClientId.getBytes("UTF-8");
            store.addRecord(data, 0, data.length);
            store.closeRecordStore();
        } catch (Exception error) { alert("Настройки", error.toString()); }
    }

    private void loadData() {
        library = loadVector(LIBRARY_STORE);
        favorites = loadVector(FAVORITES_STORE);
        playlists = loadVector(PLAYLIST_STORE);
    }

    private void saveData() {
        saveVector(LIBRARY_STORE, library);
        saveVector(FAVORITES_STORE, favorites);
        saveVector(PLAYLIST_STORE, playlists);
    }

    private Vector loadVector(String storeName) {
        Vector v = new Vector();
        try {
            RecordStore rs = RecordStore.openRecordStore(storeName, false);
            RecordEnumeration en = rs.enumerateRecords(null, null, false);
            while (en.hasNextElement()) v.addElement(new String(rs.getRecord(en.nextRecordId()), "UTF-8"));
            en.destroy(); rs.closeRecordStore();
        } catch (Exception e) { }
        return v;
    }

    private void saveVector(String storeName, Vector v) {
        try {
            try { RecordStore.deleteRecordStore(storeName); } catch (Exception e) { }
            RecordStore rs = RecordStore.openRecordStore(storeName, true);
            for (int i = 0; i < v.size(); i++) {
                byte[] b = ((String)v.elementAt(i)).getBytes("UTF-8");
                rs.addRecord(b, 0, b.length);
            }
            rs.closeRecordStore();
        } catch (Exception e) { alert("Сохранение", e.toString()); }
    }

    private String fileExtension(String value) {
        if (value == null) return "";
        String s = value.trim().toLowerCase();
        if (s.startsWith("http://") || s.startsWith("https://")) {
            int query = s.indexOf('?');
            if (query >= 0) s = s.substring(0, query);
            int fragment = s.indexOf('#');
            if (fragment >= 0) s = s.substring(0, fragment);
        }
        while (s.endsWith("/") || s.endsWith(" ")) s = s.substring(0, s.length() - 1);
        int slash = s.lastIndexOf('/');
        if (slash >= 0) s = s.substring(slash + 1);
        int dot = s.lastIndexOf('.');
        return dot >= 0 ? s.substring(dot) : "";
    }

    private boolean isAudio(String value) {
        String ext = fileExtension(value);
        return ext.equals(".mp3") || ext.equals(".mp2") || ext.equals(".mpga") ||
               ext.equals(".wav") || ext.equals(".wave") || ext.equals(".mid") ||
               ext.equals(".midi") || ext.equals(".amr") || ext.equals(".awb") ||
               ext.equals(".aac") || ext.equals(".m4a") || ext.equals(".m4b") ||
               ext.equals(".3gp") || ext.equals(".3gpp") || ext.equals(".wma") ||
               ext.equals(".ogg") || ext.equals(".oga") || ext.equals(".flac") ||
               ext.equals(".opus") || ext.equals(".aif") || ext.equals(".aiff") ||
               ext.equals(".au");
    }

    private String contentType(String uri) {
        String ext = fileExtension(uri);
        if (ext.equals(".mp3") || ext.equals(".mp2") || ext.equals(".mpga")) return "audio/mpeg";
        if (ext.equals(".wav") || ext.equals(".wave")) return "audio/x-wav";
        if (ext.equals(".mid") || ext.equals(".midi")) return "audio/midi";
        if (ext.equals(".amr") || ext.equals(".awb")) return "audio/amr";
        if (ext.equals(".aac")) return "audio/aac";
        if (ext.equals(".m4a") || ext.equals(".m4b") || ext.equals(".mp4")) return "audio/mp4";
        if (ext.equals(".ogg") || ext.equals(".oga")) return "audio/ogg";
        if (ext.equals(".flac")) return "audio/flac";
        if (ext.equals(".opus")) return "audio/opus";
        if (ext.equals(".3gp") || ext.equals(".3gpp")) return "audio/3gpp";
        if (ext.equals(".aif") || ext.equals(".aiff")) return "audio/x-aiff";
        if (ext.equals(".au")) return "audio/basic";
        return "audio/x-ms-wma";
    }

    private String titleFromUri(String uri) {
        int p = uri.lastIndexOf('/');
        String s = p >= 0 ? uri.substring(p + 1) : uri;
        return s;
    }

    private String safeName(String s) {
        StringBuffer b = new StringBuffer();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) b.append(c);
            else b.append('_');
        }
        return b.toString();
    }

    private String encode(String s) {
        StringBuffer b = new StringBuffer();
        try {
            byte[] a = s.getBytes("UTF-8");
            for (int i = 0; i < a.length; i++) {
                int n = a[i] & 255;
                if ((n >= 65 && n <= 90) || (n >= 97 && n <= 122) || (n >= 48 && n <= 57) || n == 45 || n == 95 || n == 46) b.append((char)n);
                else if (n == 32) b.append("%20");
                else { b.append('%'); b.append("0123456789ABCDEF".charAt(n >> 4)); b.append("0123456789ABCDEF".charAt(n & 15)); }
            }
        } catch (Exception e) { }
        return b.toString();
    }

    private String timeText(long micros) {
        if (micros < 0) return "--:--";
        long sec = micros / 1000000L;
        return (sec / 60) + ":" + ((sec % 60 < 10) ? "0" : "") + (sec % 60);
    }

    private void alert(String title, String message) {
        Alert a = new Alert(title, message, null, AlertType.INFO);
        a.setTimeout(5000);
        display.setCurrent(a);
    }

    public void commandAction(Command c, Displayable d) {
        if (d == homeCanvas) {
            if (c == OPEN) openHomeSelection(homeCanvas.selected);
            else if (c.getLabel().equals("Сейчас")) showNowPlaying();
            return;
        }
        if (d == playerCanvas) {
            if (c == BACK) showHome();
            else if (c == PLAY || c == PAUSE) togglePause();
            else if (c == PREV) previousTrack();
            else if (c == NEXT) nextTrack();
            else if (c == STOP) { stopPlayer(); showNowPlaying(); }
            else if (c == FAVORITE) addCurrentToFavorites();
            return;
        }
        if (d == jamendoCanvas) {
            int selected = jamendoCanvas.selected;
            if (c == BACK) showCatalogMenu();
            else if (c == PLAY) playJamendoTrack(selected);
            else if (c == FAVORITE && selected >= 0 && selected < jamendoUrls.size()) {
                String stream = (String)jamendoUrls.elementAt(selected);
                if (!favorites.contains(stream)) { favorites.addElement(stream); saveVector(FAVORITES_STORE, favorites); }
                alert("Избранное", "Добавлено: " + jamendoDisplayTitle(selected));
            } else if (c == MORE && jamendoHasMore) beginJamendoLoad(jamendoMode, jamendoQuery, jamendoGenre, false);
            return;
        }

        if (c == BACK) {
            if (d == folderList) { currentFolder = ""; showHome(); }
            else showHome();
            return;
        }
        if (d == home) {
            int n = home.getSelectedIndex();
            if (n == 0) showNowPlaying();
            else if (n == 1) showLibrary();
            else if (n == 2) { currentFolder = ""; showFolderBrowser(); }
            else if (n == 3) showFavorites();
            else if (n == 4) showPlaylists();
            else if (n == 5) showCatalogMenu();
            else if (n == 6) showJamendoConfig();
            else if (n == 7) showUrlEntry();
            else showSettings();
        } else if (d == folderList) {
            if (c == SCAN) scanLocalMusic();
            else if (c == SCAN_FOLDER) scanCurrentFolder();
            else if (c == ADD || c == List.SELECT_COMMAND) openFolderSelection();
        } else if (d == trackList) {
            if (c == PLAY || c == List.SELECT_COMMAND) playFrom(library, trackList.getSelectedIndex());
            else if (c == ADD_TO_LIST) addCurrentToPlaylist();
            else if (c == REMOVE) removeSelected(library, trackList, LIBRARY_STORE);
        } else if (d == favoritesList) {
            if (c == PLAY || c == List.SELECT_COMMAND) playFrom(favorites, favoritesList.getSelectedIndex());
            else if (c == REMOVE) removeSelected(favorites, favoritesList, FAVORITES_STORE);
            else if (c == CLEAR) { favorites.removeAllElements(); saveData(); showFavorites(); }
        } else if (d == playlistsList) {
            if (c == NEW_LIST) createPlaylist();
            else if (c == ADD_TO_LIST) addCurrentToPlaylist();
            else if (c == List.SELECT_COMMAND) openPlaylist(playlistsList.getSelectedIndex());
        } else if (d == catalogMenu) {
            int selected = catalogMenu.getSelectedIndex();
            if (c == List.SELECT_COMMAND) {
                if (selected == 0) beginJamendoLoad("recommend", "", "", true);
                else if (selected == 1) beginJamendoLoad("popular", "", "", true);
                else if (selected == 2) beginJamendoLoad("new", "", "", true);
                else if (selected == 3) beginJamendoLoad("genre", "", "rock", true);
                else if (selected == 4) beginJamendoLoad("genre", "", "electronic", true);
                else if (selected == 5) beginJamendoLoad("genre", "", "jazz", true);
                else if (selected == 6) beginJamendoLoad("genre", "", "classical", true);
                else if (selected == 7) beginJamendoLoad("genre", "", "hiphop", true);
                else if (selected == 8) beginJamendoLoad("genre", "", "relaxation", true);
                else if (selected == 9) showSearch();
            }
        } else if (d == jamendoList) {
            int selected = jamendoList.getSelectedIndex();
            if (c == MORE) beginJamendoLoad(jamendoMode, jamendoQuery, jamendoGenre, false);
            else if (c == PLAY || c == List.SELECT_COMMAND) playJamendoTrack(selected);
            else if (c == FAVORITE && selected >= 0 && selected < jamendoUrls.size()) {
                String stream = (String)jamendoUrls.elementAt(selected);
                if (!favorites.contains(stream)) {
                    favorites.addElement(stream);
                    saveVector(FAVORITES_STORE, favorites);
                }
                alert("Избранное", "Добавлено: " + jamendoTitles.elementAt(selected));
            }
        } else if (d == nowForm) {
            if (c == PLAY || c == PAUSE) togglePause();
            else if (c == STOP) { stopPlayer(); showNowPlaying(); }
            else if (c == NEXT) nextTrack();
            else if (c == PREV) previousTrack();
            else if (c == FAVORITE) addCurrentToFavorites();
            if (volumeGauge != null && volume != null) volume.setLevel(volumeGauge.getValue());
            if (seekGauge != null && player != null && duration > 0) {
                try { player.setMediaTime((duration * seekGauge.getValue()) / 100); } catch (Exception e) { }
            }
        }
    }
} || c == '&' || c == 39 ||
                c == '(' || c == ')' || c == '*' || c == '+' || c == ',' ||
                c == ';' || c == '=' || c == ':' || c == '@' || c == '/';
            if (safe) out.append((char)c);
            else {
                out.append('%');
                out.append(hex.charAt((c >> 4) & 15));
                out.append(hex.charAt(c & 15));
            }
        }
        return out.toString();
    }

    private Vector folderEntries = new Vector();

    private void openFolderSelection() {
        int n = folderList.getSelectedIndex();
        if (n < 0 || n >= folderEntries.size()) return;
        String uri = (String)folderEntries.elementAt(n);
        if (uri.equals("..")) {
            int p = currentFolder.lastIndexOf('/', currentFolder.length() - 2);
            if (p >= 0) currentFolder = currentFolder.substring(0, p + 1);
            else currentFolder = "";
            showFolderBrowser();
            return;
        }
        try {
            FileConnection fc = (FileConnection)Connector.open(uri, Connector.READ);
            boolean dir = fc.isDirectory() || uri.endsWith("/");
            String fileName = fc.getName();
            boolean audioFile = isAudio(uri) || isAudio(fileName);
            fc.close();

            // JSR-75 providers differ: some require a trailing slash when
            // opening a directory returned by FileConnection.list().
            if (!dir && !uri.endsWith("/")) {
                FileConnection directoryProbe = null;
                try {
                    directoryProbe = (FileConnection)Connector.open(uri + "/", Connector.READ);
                    dir = directoryProbe.exists() && directoryProbe.isDirectory();
                } catch (Exception ignored) {
                } finally {
                    try { if (directoryProbe != null) directoryProbe.close(); } catch (Exception ignored) { }
                }
            }

            if (dir) {
                currentFolder = uri;
                if (!currentFolder.endsWith("/")) currentFolder += "/";
                showFolderBrowser();
            } else if (audioFile) {
                addLibrary(uri);
                alert("Моя музыка", "Добавлено: " + titleFromUri(uri));
            } else {
                alert("Файл", "Этот тип файла не распознан как аудио.");
            }
        } catch (Exception e) { alert("Ошибка файла", e.toString()); }
    }

    private void addLibrary(String uri) {
        if (!library.contains(uri)) {
            library.addElement(uri);
            saveVector(LIBRARY_STORE, library);
        }
    }

    /** Scan every storage root. */
    private void scanLocalMusic() {
        startLocalScan(null, true);
    }

    /** Scan only the folder currently open in the folder browser. */
    private void scanCurrentFolder() {
        String target = currentFolder;
        if (target == null || target.length() == 0) {
            int n = folderList == null ? -1 : folderList.getSelectedIndex();
            if (n < 0 || n >= folderEntries.size()) {
                alert("Сканирование папки", "Откройте нужную папку или выберите карту памяти.");
                return;
            }
            String selected = (String)folderEntries.elementAt(n);
            if ("..".equals(selected)) {
                alert("Сканирование папки", "Сначала откройте нужную папку.");
                return;
            }
            target = selected;
        }
        if (!target.endsWith("/")) target += "/";
        startLocalScan(target, false);
    }

    private void startLocalScan(final String target, final boolean allRoots) {
        final String title = allRoots ? "Сканируем всю память..." : "Сканируем выбранную папку...";
        final Alert progress = new Alert("Моя музыка", title, null, AlertType.INFO);
        progress.setTimeout(Alert.FOREVER);
        display.setCurrent(progress);
        Thread scanner = new Thread(new Runnable() {
            public void run() {
                final int[] counts = new int[] { 0, 0, 0 };
                try {
                    if (allRoots) {
                        Enumeration roots = FileSystemRegistry.listRoots();
                        while (roots.hasMoreElements() && counts[2] < 10000) {
                            String root = (String)roots.nextElement();
                            String uri = root.startsWith("file:///") ? root : "file:///" + root;
                            if (!uri.endsWith("/")) uri += "/";
                            scanMusicDirectory(uri, 0, counts);
                        }
                    } else {
                        scanMusicDirectory(target, 0, counts);
                    }
                } catch (final Exception error) {
                    display.callSerially(new Runnable() {
                        public void run() {
                            alert("Сканирование", "Не удалось прочитать папку: " + error.toString());
                        }
                    });
                    return;
                }
                display.callSerially(new Runnable() {
                    public void run() {
                        saveVector(LIBRARY_STORE, library);
                        alert("Сканирование завершено",
                            "Найдено аудиофайлов: " + counts[0] +
                            "\nНовых добавлено: " + counts[1] +
                            "\nВсего в «Моей музыке»: " + library.size());
                        showLibrary();
                    }
                });
            }
        });
        scanner.start();
    }

    private void scanMusicDirectory(String uri, int depth, int[] counts) {
        if (depth > 12 || counts[2] >= 10000) return;
        FileConnection directory = null;
        Vector children = new Vector();
        try {
            directory = (FileConnection)Connector.open(uri, Connector.READ);
            if (!directory.isDirectory()) return;
            Enumeration names = directory.list();
            while (names.hasMoreElements() && counts[2] < 10000) {
                String name = (String)names.nextElement();
                String child = uri + name;
                counts[2]++;

                // JSR-75 marks directory entries with a trailing slash.
                // Use that marker instead of opening every file just to ask
                // isDirectory(); this avoids repeated security checks for files.
                if (name.endsWith("/")) {
                    children.addElement(child);
                } else if (isAudio(name)) {
                    counts[0]++;
                    if (!library.contains(child)) {
                        library.addElement(child);
                        counts[1]++;
                    }
                }
            }
        } catch (Exception ignored) {
            // Some system and protected folders cannot be read; continue elsewhere.
        } finally {
            try { if (directory != null) directory.close(); } catch (Exception ignored) { }
        }

        for (int i = 0; i < children.size() && counts[2] < 10000; i++) {
            String child = (String)children.elementAt(i);
            scanMusicDirectory(child, depth + 1, counts);
        }
    }

    private void playFrom(Vector source, int index) {
        if (index < 0 || index >= source.size()) return;
        queue = new Vector();
        queueTitles = new Vector();
        for (int i = 0; i < source.size(); i++) { queue.addElement(source.elementAt(i)); queueTitles.addElement(titleFromUri((String)source.elementAt(i))); }
        queueIndex = index;
        playCurrent();
    }

    private void playCurrent() {
        if (queueIndex < 0 || queueIndex >= queue.size()) return;
        currentUrl = (String)queue.elementAt(queueIndex);
        currentTitle = (queueIndex < queueTitles.size()) ? (String)queueTitles.elementAt(queueIndex) : titleFromUri(currentUrl);
        stopPlayer();
        try {
            if (currentUrl.startsWith("file:///")) {
                activeFile = (FileConnection)Connector.open(currentUrl, Connector.READ);
                activeStream = activeFile.openInputStream();
                player = Manager.createPlayer(activeStream, contentType(currentUrl));
            } else if (currentUrl.indexOf("jamendo.com") >= 0) {
                player = createJamendoStreamPlayer(currentUrl);
            } else {
                player = Manager.createPlayer(currentUrl);
            }
            player.addPlayerListener(this);
            player.realize();
            player.prefetch();
            volume = (VolumeControl)player.getControl("VolumeControl");
            volumeUnavailable = (volume == null);
            if (volume != null) volume.setLevel(75);
            duration = player.getDuration();
            player.start();
            paused = false;
            showNowPlaying();
        } catch (Exception e) {
            stopPlayer();
            alert("Не удалось воспроизвести", e.toString() + "\nФормат может не поддерживаться телефоном.");
        }
    }

    /**
     * Resolve Jamendo HTTPS/CDN redirects through JSR-118, then pass an
     * explicitly typed MP3 stream to MMAPI.
     */
    /**
     * Resolve Jamendo redirects. Prefer a URL locator because some older
     * Nokia MMAPI implementations cannot create a player from a network
     * InputStream even when the stream itself is valid MP3.
     */
    private Player createJamendoStreamPlayer(String url) throws Exception {
        String target = url;
        for (int attempt = 0; attempt < 6; attempt++) {
            HttpConnection connection = (HttpConnection)Connector.open(target, Connector.READ, true);
            connection.setRequestMethod(HttpConnection.GET);
            connection.setRequestProperty("User-Agent", "OpenMusicPlayer5730/0.5");
            connection.setRequestProperty("Accept", "audio/mpeg,audio/*,*/*");
            int status = connection.getResponseCode();

            if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                String location = connection.getHeaderField("Location");
                connection.close();
                if (location == null || location.length() == 0) {
                    throw new IOException("Jamendo: перенаправление без адреса.");
                }
                if (location.startsWith("//")) {
                    int schemeEnd = target.indexOf(':');
                    target = (schemeEnd > 0 ? target.substring(0, schemeEnd) : "https") + ":" + location;
                } else if (location.startsWith("/")) {
                    int schemeEnd = target.indexOf("://");
                    int hostEnd = target.indexOf('/', schemeEnd + 3);
                    String origin = hostEnd < 0 ? target : target.substring(0, hostEnd);
                    target = origin + location;
                } else {
                    target = location;
                }
                continue;
            }

            if (status != 200 && status != 206) {
                connection.close();
                throw new IOException("Jamendo HTTP " + status);
            }

            String mime = connection.getHeaderField("Content-Type");
            if (mime != null && mime.toLowerCase().indexOf("text/html") >= 0) {
                connection.close();
                throw new IOException("Jamendo вернул веб-страницу вместо MP3.");
            }

            try {
                Player directPlayer = Manager.createPlayer(target);
                connection.close();
                return directPlayer;
            } catch (Exception directError) {
                activeHttp = connection;
                activeStream = connection.openInputStream();
                try {
                    return Manager.createPlayer(activeStream, "audio/mpeg");
                } catch (Exception streamError) {
                    try { activeStream.close(); } catch (Exception ignored) { }
                    try { connection.close(); } catch (Exception ignored) { }
                    activeStream = null;
                    activeHttp = null;
                    throw new IOException("MMAPI не принял поток Jamendo. URL-плеер: " +
                        directError.toString() + "; поток: " + streamError.toString());
                }
            }
        }
        throw new IOException("Слишком много перенаправлений Jamendo.");
    }

    private void showNowPlaying() {
        if (playerCanvas == null) playerCanvas = new PlayerCanvas();
        display.setCurrent(playerCanvas);
        playerCanvas.repaint();
    }

    private void seekBy(long delta) {
        if (player == null) { alert("Перемотка", "Сначала запустите трек."); return; }
        try {
            long current = player.getMediaTime();
            long target = current + delta * 1000000L;
            if (target < 0) target = 0;
            if (duration > 0 && target > duration) target = duration;
            long actual = player.setMediaTime(target);
            if (actual < 0) throw new Exception("Перемотка не поддерживается этим потоком");
        } catch (Exception e) {
            alert("Перемотка недоступна", "Этот аудиопоток или плеер телефона не поддерживает перемотку.");
        }
        if (playerCanvas != null) playerCanvas.repaint();
    }

    private void changeVolume(int delta) {
        if (volume == null) { volumeUnavailable = true; if (playerCanvas != null) playerCanvas.repaint(); return; }
        int level = volume.getLevel() + delta;
        if (level < 0) level = 0;
        if (level > 100) level = 100;
        volume.setLevel(level);
        if (playerCanvas != null) playerCanvas.repaint();
    }

    private class PlayerCanvas extends Canvas {
        PlayerCanvas() {
            setFullScreenMode(true);
            addCommand(PREV); addCommand(NEXT); addCommand(PLAY);
            addCommand(STOP); addCommand(FAVORITE); addCommand(BACK);
            setCommandListener(YandexMusicMIDlet.this);
        }
        protected void paint(Graphics g) {
            int w = getWidth(), h = getHeight();
            g.setColor(15,16,21); g.fillRect(0,0,w,h);
            g.setColor(255,91,48); g.fillRect(0,0,w,4);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_LARGE));
            g.drawString("СЕЙЧАС ИГРАЕТ",12,18,Graphics.LEFT|Graphics.TOP);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_MEDIUM));
            g.drawString(shortText(currentTitle,25),12,66,Graphics.LEFT|Graphics.TOP);
            g.setColor(170,176,188);
            g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_PLAIN,Font.SIZE_SMALL));
            g.drawString(player == null ? "Остановлено" : (paused ? "Пауза" : "Воспроизведение"),12,92,Graphics.LEFT|Graphics.TOP);
            long pos = 0;
            if (player != null) try { pos = player.getMediaTime(); } catch(Exception ignored) {}
            g.setColor(54,57,67); g.fillRoundRect(12,132,w-24,7,5,5);
            if (duration > 0) {
                int pw = (int)(((long)(w-24) * pos) / duration);
                if (pw < 0) pw = 0; if (pw > w-24) pw = w-24;
                g.setColor(255,91,48); g.fillRoundRect(12,132,pw,7,5,5);
            }
            g.setColor(210,213,220);
            g.drawString(timeText(pos)+" / "+timeText(duration),12,145,Graphics.LEFT|Graphics.TOP);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_MEDIUM));
            g.drawString("◀     "+(paused ? "▶" : "Ⅱ")+"     ▶",w/2,190,Graphics.HCENTER|Graphics.TOP);
            g.setColor(175,181,192);
            g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_PLAIN,Font.SIZE_SMALL));
            g.drawString("← / →  предыдущий / следующий",12,225,Graphics.LEFT|Graphics.TOP);
            g.drawString("4 / 6  перемотка на 10 сек",12,241,Graphics.LEFT|Graphics.TOP);
            g.drawString(volume == null ? "Боковые клавиши телефона — звук" : "↑ / ↓  громкость     5  стоп",12,257,Graphics.LEFT|Graphics.TOP);
            g.drawString("OK  пауза / продолжить",12,273,Graphics.LEFT|Graphics.TOP);
            g.setColor(255,120,88);
            g.drawString("Громкость: "+(volume == null ? "клавишами телефона" : volume.getLevel()+"%"),12,h-25,Graphics.LEFT|Graphics.TOP);
        }
        protected void keyPressed(int keyCode) {
            int action = getGameAction(keyCode);
            if (action == LEFT) previousTrack();
            else if (action == RIGHT) nextTrack();
            else if (action == UP) changeVolume(5);
            else if (action == DOWN) changeVolume(-5);
            else if (action == FIRE) togglePause();
            else if (keyCode == KEY_NUM4) seekBy(-10);
            else if (keyCode == KEY_NUM6) seekBy(10);
            else if (keyCode == KEY_NUM5) { stopPlayer(); repaint(); }
            repaint();
        }
    }

    private void togglePause() {
        if (player == null) { if (queue.size() > 0) playCurrent(); return; }
        try {
            if (paused) { player.start(); paused = false; }
            else { player.stop(); paused = true; }
            showNowPlaying();
        } catch (Exception e) { alert("Плеер", e.toString()); }
    }

    private void stopPlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception e) { }
            try { player.deallocate(); } catch (Exception e) { }
            try { player.close(); } catch (Exception e) { }
            player = null;
        }
        try { if (activeStream != null) activeStream.close(); } catch (Exception e) { }
        try { if (activeFile != null) activeFile.close(); } catch (Exception e) { }
        try { if (activeHttp != null) activeHttp.close(); } catch (Exception e) { }
        activeStream = null; activeFile = null; activeHttp = null; volume = null; volumeUnavailable = false;
        paused = false;
    }

    private void nextTrack() {
        if (queue.size() == 0) return;
        if (shuffle && queue.size() > 1) {
            int next = queueIndex;
            while (next == queueIndex) next = Math.abs((int)(System.currentTimeMillis() % queue.size()));
            queueIndex = next;
        } else if (queueIndex + 1 < queue.size()) queueIndex++;
        else if (repeat) queueIndex = 0;
        else { stopPlayer(); showHome(); return; }
        playCurrent();
    }

    private void previousTrack() {
        if (queue.size() == 0) return;
        if (queueIndex > 0) queueIndex--;
        else if (repeat) queueIndex = queue.size() - 1;
        playCurrent();
    }

    public void playerUpdate(Player p, String event, Object data) {
        if (PlayerListener.END_OF_MEDIA.equals(event)) nextTrack();
        else if (PlayerListener.ERROR.equals(event)) alert("Ошибка воспроизведения", String.valueOf(data));
    }

    private void addCurrentToFavorites() {
        if (currentUrl.length() == 0) return;
        if (!favorites.contains(currentUrl)) {
            favorites.addElement(currentUrl);
            saveVector(FAVORITES_STORE, favorites);
        }
        alert("Избранное", "Добавлено в избранное.");
    }

    private void removeSelected(Vector source, List list, String store) {
        int n = list.getSelectedIndex();
        if (n >= 0 && n < source.size()) {
            source.removeElementAt(n);
            saveVector(store, source);
            if (store.equals(LIBRARY_STORE)) showLibrary(); else showFavorites();
        }
    }

    private void createPlaylist() {
        final TextBox box = new TextBox("Новый плейлист", "", 32, TextField.ANY);
        box.addCommand(SAVE); box.addCommand(BACK);
        box.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showPlaylists();
                else {
                    String name = box.getString().trim();
                    if (name.length() > 0 && !playlists.contains(name)) {
                        playlists.addElement(name);
                        saveVector(PLAYLIST_STORE, playlists);
                    }
                    showPlaylists();
                }
            }
        });
        display.setCurrent(box);
    }

    private void addCurrentToPlaylist() {
        if (currentUrl.length() == 0) { alert("Плейлист", "Сначала запустите композицию."); return; }
        if (playlists.size() == 0) { createPlaylist(); return; }
        List l = new List("Добавить в плейлист", List.IMPLICIT);
        for (int i = 0; i < playlists.size(); i++) l.append((String)playlists.elementAt(i), null);
        l.addCommand(BACK);
        l.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showPlaylists();
                else if (c == List.SELECT_COMMAND) {
                    int n = ((List)d).getSelectedIndex();
                    if (n >= 0) {
                        String key = "YM_PL_" + safeName((String)playlists.elementAt(n));
                        Vector v = loadVector(key);
                        if (!v.contains(currentUrl)) v.addElement(currentUrl);
                        saveVector(key, v);
                        alert("Плейлист", "Композиция добавлена.");
                    }
                }
            }
        });
        display.setCurrent(l);
    }

    private void openPlaylist(int index) {
        if (index < 0 || index >= playlists.size()) return;
        String key = "YM_PL_" + safeName((String)playlists.elementAt(index));
        final String playlistName = (String)playlists.elementAt(index);
        final Vector playlistTracks = loadVector(key);
        List l = makeTrackList(playlistName, playlistTracks);
        l.addCommand(PLAY); l.addCommand(BACK);
        l.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showPlaylists();
                else if (c == PLAY || c == List.SELECT_COMMAND) {
                    playFrom(playlistTracks, ((List)d).getSelectedIndex());
                }
            }
        });
        display.setCurrent(l);
    }

    private void showCatalogMenu() {
        if (jamendoClientId.length() == 0) {
            alert("Jamendo API", "Сначала укажите Client ID в настройках.");
            showJamendoConfig();
            return;
        }
        catalogMenu = new List("Каталог Jamendo", List.IMPLICIT);
        catalogMenu.append("Рекомендации Jamendo", null);
        catalogMenu.append("Популярное на Jamendo", null);
        catalogMenu.append("Новые композиции", null);
        catalogMenu.append("Рок", null);
        catalogMenu.append("Электронная музыка", null);
        catalogMenu.append("Джаз", null);
        catalogMenu.append("Классика", null);
        catalogMenu.append("Хип-хоп", null);
        catalogMenu.append("Релакс", null);
        catalogMenu.append("Поиск по названию", null);
        catalogMenu.addCommand(BACK);
        catalogMenu.setCommandListener(this);
        display.setCurrent(catalogMenu);
    }

    private void showSearch() {
        final TextBox box = new TextBox("Поиск треков Jamendo", "", 100, TextField.ANY);
        box.addCommand(SEARCH); box.addCommand(BACK);
        box.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) { showCatalogMenu(); return; }
                final String query = box.getString().trim();
                if (query.length() == 0) { alert("Поиск", "Введите название композиции."); return; }
                beginJamendoLoad("search", query, "", true);
            }
        });
        display.setCurrent(box);
    }

    private void beginJamendoLoad(final String mode, final String query, final String genre, final boolean reset) {
        if (jamendoClientId.length() == 0) {
            alert("Jamendo API", "Сначала укажите Client ID в настройках.");
            showJamendoConfig();
            return;
        }
        if (reset) {
            jamendoMode = mode;
            jamendoQuery = query;
            jamendoGenre = genre;
            jamendoOffset = 0;
            jamendoHasMore = false;
            jamendoCatalogTitle = mode.equals("recommend") ? "Рекомендации Jamendo" :
                (mode.equals("popular") ? "Популярное на Jamendo" :
                (mode.equals("new") ? "Новинки" :
                (mode.equals("genre") ? "Жанр: " + genre : "Поиск: " + query)));
            jamendoUrls = new Vector();
            jamendoTitles = new Vector();
            jamendoLicenses = new Vector();
            jamendoArtists = new Vector();
            jamendoCoverUrls = new Vector();
            jamendoCovers = new Vector();
        }
        Alert wait = new Alert("Jamendo", "Загружаем список треков...", null, AlertType.INFO);
        wait.setTimeout(Alert.FOREVER);
        display.setCurrent(wait);
        Thread worker = new Thread(new Runnable() {
            public void run() {
                try {
                    requestJamendoPage();
                    display.callSerially(new Runnable() {
                        public void run() { showJamendoResults(); }
                    });
                } catch (final Exception error) {
                    display.callSerially(new Runnable() {
                        public void run() { alert("Ошибка Jamendo", error.toString()); }
                    });
                }
            }
        });
        worker.start();
    }

    private void showJamendoConfig() {
        final TextBox box = new TextBox("Jamendo Client ID", jamendoClientId, 80, TextField.ANY);
        box.addCommand(SAVE); box.addCommand(BACK);
        box.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) { showHome(); return; }
                jamendoClientId = box.getString().trim();
                saveConfig();
                alert("Jamendo", jamendoClientId.length() == 0 ? "Client ID очищен." : "Client ID сохранён.");
                showHome();
            }
        });
        display.setCurrent(box);
    }

    private void requestJamendoPage() throws Exception {
        String request;
        request = "https://api.jamendo.com/v3.0/tracks/?client_id=" + encode(jamendoClientId) +
            "&format=json&limit=30&offset=" + jamendoOffset +
            "&audioformat=mp31&include=licenses&type=single+albumtrack";
        if (jamendoMode.equals("popular")) request += "&order=popularity_total_desc&groupby=artist_id";
        else if (jamendoMode.equals("recommend")) request += "&featured=1&boost=popularity_month&groupby=artist_id";
        else if (jamendoMode.equals("new")) request += "&order=releasedate_desc";
        else if (jamendoMode.equals("genre")) request += "&featured=1&tags=" + encode(jamendoGenre);
        else if (jamendoMode.equals("search")) request += "&namesearch=" + encode(jamendoQuery);

        HttpConnection connection = null;
        InputStream input = null;
        try {
            connection = (HttpConnection)Connector.open(request, Connector.READ, true);
            connection.setRequestMethod(HttpConnection.GET);
            connection.setRequestProperty("Accept", "application/json");
            int status = connection.getResponseCode();
            if (status != 200) throw new IOException("HTTP " + status);
            input = connection.openInputStream();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[512];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            String json = new String(output.toByteArray(), "UTF-8");
            int headersStart = json.indexOf("\"headers\"");
            int headersOpen = headersStart < 0 ? -1 : json.indexOf('{', headersStart);
            int headersClose = headersOpen < 0 ? -1 : findJsonObjectEnd(json, headersOpen);
            if (headersClose < 0) throw new IOException("Некорректный ответ Jamendo API.");
            String headers = json.substring(headersOpen, headersClose + 1);
            String apiStatus = jsonField(headers, "status");
            if (!"success".equals(apiStatus)) {
                String apiError = jsonField(headers, "error_message");
                if (apiError.length() == 0) apiError = "неизвестная ошибка API";
                throw new IOException("Jamendo: " + apiError);
            }
            int before = jamendoUrls.size();
            parseJamendoResults(json);
            int added = jamendoUrls.size() - before;
            jamendoHasMore = added == 30;
            jamendoOffset += added;
            if (jamendoUrls.size() == 0) throw new IOException("В этом разделе пока нет треков.");
        } finally {
            try { if (input != null) input.close(); } catch (Exception ignored) { }
            try { if (connection != null) connection.close(); } catch (Exception ignored) { }
        }
    }

    private void parseJamendoResults(String json) {
        int position = json.indexOf("results");
        if (position < 0) return;
        position = json.indexOf('[', position);
        if (position < 0) return;
        while (position < json.length()) {
            int open = json.indexOf('{', position);
            if (open < 0) break;
            int close = findJsonObjectEnd(json, open);
            if (close < 0) break;
            String object = json.substring(open, close + 1);
            String audio = jsonField(object, "audio");
            String title = jsonField(object, "name");
            String artist = jsonField(object, "artist_name");
            String cover = jsonField(object, "album_image");
            String license = jsonField(object, "license_ccurl");
            if (audio.length() > 0) {
                jamendoUrls.addElement(audio);
                jamendoTitles.addElement(title);
                jamendoArtists.addElement(artist);
                jamendoCoverUrls.addElement(cover);
                jamendoCovers.addElement(null);
                jamendoLicenses.addElement(license);
            }
            position = close + 1;
            int comma = json.indexOf(',', position);
            int arrayEnd = json.indexOf(']', position);
            if (arrayEnd >= 0 && (comma < 0 || arrayEnd < comma)) break;
            if (comma < 0) break;
            position = comma + 1;
        }
    }

    private int findJsonObjectEnd(String json, int start) {
        int depth = 0;
        boolean quoted = false;
        boolean escaped = false;
        for (int i = start; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (quoted) {
                if (escaped) escaped = false;
                else if (ch == (char)92) escaped = true;
                else if (ch == (char)34) quoted = false;
            } else {
                if (ch == (char)34) quoted = true;
                else if (ch == '{') depth++;
                else if (ch == '}') {
                    depth--;
                    if (depth == 0) return i;
                }
            }
        }
        return -1;
    }

    private String jsonField(String object, String field) {
        String key = ((char)34) + field + ((char)34);
        int position = object.indexOf(key);
        if (position < 0) return "";
        position = object.indexOf(':', position + key.length());
        if (position < 0) return "";
        position++;
        while (position < object.length() && object.charAt(position) <= ' ') position++;
        if (position >= object.length() || object.charAt(position) != (char)34) return "";
        position++;
        StringBuffer value = new StringBuffer();
        boolean escaped = false;
        for (int i = position; i < object.length(); i++) {
            char ch = object.charAt(i);
            if (escaped) {
                if (ch == 'n' || ch == 'r' || ch == 't') value.append(' ');
                else if (ch == 'u' && i + 4 < object.length()) {
                    try { value.append((char)Integer.parseInt(object.substring(i + 1, i + 5), 16)); i += 4; }
                    catch (Exception ignored) { }
                } else value.append(ch);
                escaped = false;
            } else if (ch == (char)92) escaped = true;
            else if (ch == (char)34) break;
            else value.append(ch);
        }
        return value.toString();
    }

    private String jamendoDisplayTitle(int index) {
        if (index < 0 || index >= jamendoTitles.size()) return "";
        String artist = index < jamendoArtists.size() ? (String)jamendoArtists.elementAt(index) : "";
        String title = (String)jamendoTitles.elementAt(index);
        return artist.length() == 0 ? title : artist + " - " + title;
    }

    private void showJamendoResults() {
        jamendoCanvas = new JamendoCanvas();
        display.setCurrent(jamendoCanvas);
        jamendoCanvas.repaint();
        if (jamendoTitles.size() > 0) loadJamendoCover(0);
    }

    private void loadJamendoCover(final int index) {
        if (index < 0 || index >= jamendoCoverUrls.size()) return;
        if (jamendoCovers.elementAt(index) != null) return;
        final String url = (String)jamendoCoverUrls.elementAt(index);
        if (url == null || url.length() == 0) return;
        jamendoCovers.setElementAt("LOADING", index);
        Thread loader = new Thread(new Runnable() {
            public void run() {
                try {
                    Image cover = Image.createImage(url);
                    jamendoCovers.setElementAt(cover, index);
                } catch (Exception ignored) {
                    jamendoCovers.setElementAt(null, index);
                }
                if (jamendoCanvas != null) display.callSerially(new Runnable() {
                    public void run() { if (jamendoCanvas != null) jamendoCanvas.repaint(); }
                });
            }
        });
        loader.start();
    }

    private void playJamendoTrack(int index) {
        if (index < 0 || index >= jamendoUrls.size()) return;
        queue = new Vector();
        queueTitles = new Vector();
        for (int i = 0; i < jamendoUrls.size(); i++) {
            queue.addElement(jamendoUrls.elementAt(i));
            queueTitles.addElement(jamendoDisplayTitle(i));
        }
        queueIndex = index;
        currentTitle = jamendoDisplayTitle(index);
        // Keep license metadata in jamendoLicenses; never let a license popup cover playback status.
        playCurrent();
    }

    private class JamendoCanvas extends Canvas {
        private int selected = 0;
        private int top = 0;
        JamendoCanvas() {
            setFullScreenMode(true);
            addCommand(PLAY);
            addCommand(FAVORITE);
            if (jamendoHasMore) addCommand(MORE);
            addCommand(BACK);
            setCommandListener(YandexMusicMIDlet.this);
        }
        protected void paint(Graphics g) {
            int w = getWidth(), h = getHeight();
            g.setColor(15, 16, 21); g.fillRect(0, 0, w, h);
            g.setColor(255, 91, 48); g.fillRect(0, 0, w, 3);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
            g.drawString(shortText(jamendoCatalogTitle, 27), 10, 9, Graphics.LEFT | Graphics.TOP);
            g.setColor(160,165,177);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString(jamendoTitles.size() + " треков  •  Jamendo", 10, 29, Graphics.LEFT | Graphics.TOP);
            int rowH = 57;
            int listBottom = h - 58;
            int visible = (listBottom - 48) / rowH;
            if (visible < 1) visible = 1;
            if (selected < top) top = selected;
            if (selected >= top + visible) top = selected - visible + 1;
            for (int n = top; n < jamendoTitles.size() && n < top + visible; n++) {
                int y = 46 + (n - top) * rowH;
                if (n == selected) { g.setColor(54, 35, 32); g.fillRoundRect(7, y, w - 14, 52, 8, 8); }
                else { g.setColor(31, 34, 42); g.fillRoundRect(7, y, w - 14, 52, 8, 8); }
                Image cover = jamendoCovers.elementAt(n) instanceof Image ? (Image)jamendoCovers.elementAt(n) : null;
                if (cover != null) g.drawImage(cover, 12, y + 4, Graphics.LEFT | Graphics.TOP);
                else {
                    g.setColor(cover == null ? 76 : 90, 43, 38);
                    g.fillRoundRect(12, y + 4, 44, 44, 6, 6);
                    g.setColor(255, 190, 160);
                    g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_LARGE));
                    g.drawString("♫", 25, y + 12, Graphics.LEFT | Graphics.TOP);
                }
                String title = (String)jamendoTitles.elementAt(n);
                String artist = (String)jamendoArtists.elementAt(n);
                g.setColor(255,255,255);
                g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
                g.drawString(shortText(title, 23), 64, y + 9, Graphics.LEFT | Graphics.TOP);
                g.setColor(174,180,191);
                g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
                g.drawString(shortText(artist, 25), 64, y + 27, Graphics.LEFT | Graphics.TOP);
                g.setColor(255,130,94);
                g.drawString(n == selected ? "▶" : "♫", 64, y + 39, Graphics.LEFT | Graphics.TOP);
            }
            int barY = h - 53;
            g.setColor(42, 44, 53); g.fillRect(0, barY, w, 53);
            g.setColor(255, 94, 52); g.fillRect(0, barY, w, 2);
            g.setColor(255,255,255);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
            g.drawString("СЕЙЧАС ИГРАЕТ", 9, barY + 6, Graphics.LEFT | Graphics.TOP);
            g.drawString(shortText(currentTitle, 26), 9, barY + 20, Graphics.LEFT | Graphics.TOP);
            g.setColor(180,185,196);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString(player == null ? "Выберите трек" : (paused ? "Пауза" : "♫ Воспроизведение"), 9, barY + 36, Graphics.LEFT | Graphics.TOP);
            g.drawString("↑↓ выбор   OK играть", 112, barY + 36, Graphics.LEFT | Graphics.TOP);
        }
        protected void keyPressed(int keyCode) {
            int action = getGameAction(keyCode);
            if (action == UP && selected > 0) { selected--; loadJamendoCover(selected); }
            else if (action == DOWN && selected + 1 < jamendoTitles.size()) { selected++; loadJamendoCover(selected); }
            else if (action == FIRE) { playJamendoTrack(selected); return; }
            repaint();
        }
    }

    private void showUrlEntry() {
        final Form f = new Form("Открыть аудиопоток");
        urlField = new TextField("HTTP/HTTPS URL:", "", 220, TextField.URL);
        f.append(urlField);
        f.append("Можно открыть прямой аудиофайл или поток, доступный телефону.");
        f.addCommand(PLAY); f.addCommand(BACK);
        f.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showHome();
                else {
                    String url = urlField.getString().trim();
                    if (url.length() > 0) {
                        queue = new Vector(); queue.addElement(url); queueIndex = 0; playCurrent();
                    }
                }
            }
        });
        display.setCurrent(f);
    }

    private void showSettings() {
        Form f = new Form("Настройки");
        f.append("Повтор: " + (repeat ? "включён" : "выключен"));
        f.append("Случайный порядок: " + (shuffle ? "включён" : "выключен"));
        f.append("Библиотека и избранное сохраняются в памяти телефона (RMS).");
        f.append("Доступ к папкам требует JSR-75 и разрешения телефона.");
        f.addCommand(new Command("Повтор", Command.SCREEN, 1));
        f.addCommand(new Command("Случайно", Command.SCREEN, 2));
        f.addCommand(CLEAR); f.addCommand(BACK);
        f.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showHome();
                else if (c.getLabel().equals("Повтор")) { repeat = !repeat; showSettings(); }
                else if (c.getLabel().equals("Случайно")) { shuffle = !shuffle; showSettings(); }
                else if (c == CLEAR) { library.removeAllElements(); favorites.removeAllElements(); saveData(); alert("Память", "Локальные списки очищены."); }
            }
        });
        display.setCurrent(f);
    }

    private void loadConfig() {
        try {
            RecordStore store = RecordStore.openRecordStore(CONFIG_STORE, false);
            if (store.getNumRecords() > 0) jamendoClientId = new String(store.getRecord(1), "UTF-8");
            store.closeRecordStore();
        } catch (Exception ignored) { }
    }

    private void saveConfig() {
        try {
            try { RecordStore.deleteRecordStore(CONFIG_STORE); } catch (Exception ignored) { }
            RecordStore store = RecordStore.openRecordStore(CONFIG_STORE, true);
            byte[] data = jamendoClientId.getBytes("UTF-8");
            store.addRecord(data, 0, data.length);
            store.closeRecordStore();
        } catch (Exception error) { alert("Настройки", error.toString()); }
    }

    private void loadData() {
        library = loadVector(LIBRARY_STORE);
        favorites = loadVector(FAVORITES_STORE);
        playlists = loadVector(PLAYLIST_STORE);
    }

    private void saveData() {
        saveVector(LIBRARY_STORE, library);
        saveVector(FAVORITES_STORE, favorites);
        saveVector(PLAYLIST_STORE, playlists);
    }

    private Vector loadVector(String storeName) {
        Vector v = new Vector();
        try {
            RecordStore rs = RecordStore.openRecordStore(storeName, false);
            RecordEnumeration en = rs.enumerateRecords(null, null, false);
            while (en.hasNextElement()) v.addElement(new String(rs.getRecord(en.nextRecordId()), "UTF-8"));
            en.destroy(); rs.closeRecordStore();
        } catch (Exception e) { }
        return v;
    }

    private void saveVector(String storeName, Vector v) {
        try {
            try { RecordStore.deleteRecordStore(storeName); } catch (Exception e) { }
            RecordStore rs = RecordStore.openRecordStore(storeName, true);
            for (int i = 0; i < v.size(); i++) {
                byte[] b = ((String)v.elementAt(i)).getBytes("UTF-8");
                rs.addRecord(b, 0, b.length);
            }
            rs.closeRecordStore();
        } catch (Exception e) { alert("Сохранение", e.toString()); }
    }

    private boolean isAudio(String uri) {
        if (uri == null) return false;
        String s = uri.toLowerCase();
        int query = s.indexOf('?');
        if (query >= 0) s = s.substring(0, query);
        int fragment = s.indexOf('#');
        if (fragment >= 0) s = s.substring(0, fragment);
        while (s.endsWith("/") || s.endsWith(" ")) {
            s = s.substring(0, s.length() - 1);
        }
        return s.endsWith(".mp3") || s.endsWith(".wav") || s.endsWith(".mid") ||
               s.endsWith(".midi") || s.endsWith(".amr") || s.endsWith(".aac") ||
               s.endsWith(".m4a") || s.endsWith(".3gp") || s.endsWith(".mp4") ||
               s.endsWith(".wma") || s.endsWith(".ogg") || s.endsWith(".oga") ||
               s.endsWith(".flac") || s.endsWith(".opus");
    }

    private String contentType(String uri) {
        String s = uri.toLowerCase();
        if (s.endsWith(".mp3")) return "audio/mpeg";
        if (s.endsWith(".wav")) return "audio/x-wav";
        if (s.endsWith(".mid") || s.endsWith(".midi")) return "audio/midi";
        if (s.endsWith(".amr")) return "audio/amr";
        if (s.endsWith(".aac")) return "audio/aac";
        if (s.endsWith(".m4a")) return "audio/mp4";
        if (s.endsWith(".ogg") || s.endsWith(".oga")) return "audio/ogg";
        if (s.endsWith(".flac")) return "audio/flac";
        if (s.endsWith(".opus")) return "audio/opus";
        if (s.endsWith(".3gp") || s.endsWith(".mp4")) return "video/3gpp";
        return "audio/x-ms-wma";
    }

    private String titleFromUri(String uri) {
        int p = uri.lastIndexOf('/');
        String s = p >= 0 ? uri.substring(p + 1) : uri;
        return s;
    }

    private String safeName(String s) {
        StringBuffer b = new StringBuffer();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) b.append(c);
            else b.append('_');
        }
        return b.toString();
    }

    private String encode(String s) {
        StringBuffer b = new StringBuffer();
        try {
            byte[] a = s.getBytes("UTF-8");
            for (int i = 0; i < a.length; i++) {
                int n = a[i] & 255;
                if ((n >= 65 && n <= 90) || (n >= 97 && n <= 122) || (n >= 48 && n <= 57) || n == 45 || n == 95 || n == 46) b.append((char)n);
                else if (n == 32) b.append("%20");
                else { b.append('%'); b.append("0123456789ABCDEF".charAt(n >> 4)); b.append("0123456789ABCDEF".charAt(n & 15)); }
            }
        } catch (Exception e) { }
        return b.toString();
    }

    private String timeText(long micros) {
        if (micros < 0) return "--:--";
        long sec = micros / 1000000L;
        return (sec / 60) + ":" + ((sec % 60 < 10) ? "0" : "") + (sec % 60);
    }

    private void alert(String title, String message) {
        Alert a = new Alert(title, message, null, AlertType.INFO);
        a.setTimeout(5000);
        display.setCurrent(a);
    }

    public void commandAction(Command c, Displayable d) {
        if (d == homeCanvas) {
            if (c == OPEN) openHomeSelection(homeCanvas.selected);
            else if (c.getLabel().equals("Сейчас")) showNowPlaying();
            return;
        }
        if (d == playerCanvas) {
            if (c == BACK) showHome();
            else if (c == PLAY || c == PAUSE) togglePause();
            else if (c == PREV) previousTrack();
            else if (c == NEXT) nextTrack();
            else if (c == STOP) { stopPlayer(); showNowPlaying(); }
            else if (c == FAVORITE) addCurrentToFavorites();
            return;
        }
        if (d == jamendoCanvas) {
            int selected = jamendoCanvas.selected;
            if (c == BACK) showCatalogMenu();
            else if (c == PLAY) playJamendoTrack(selected);
            else if (c == FAVORITE && selected >= 0 && selected < jamendoUrls.size()) {
                String stream = (String)jamendoUrls.elementAt(selected);
                if (!favorites.contains(stream)) { favorites.addElement(stream); saveVector(FAVORITES_STORE, favorites); }
                alert("Избранное", "Добавлено: " + jamendoDisplayTitle(selected));
            } else if (c == MORE && jamendoHasMore) beginJamendoLoad(jamendoMode, jamendoQuery, jamendoGenre, false);
            return;
        }

        if (c == BACK) {
            if (d == folderList) { currentFolder = ""; showHome(); }
            else showHome();
            return;
        }
        if (d == home) {
            int n = home.getSelectedIndex();
            if (n == 0) showNowPlaying();
            else if (n == 1) showLibrary();
            else if (n == 2) { currentFolder = ""; showFolderBrowser(); }
            else if (n == 3) showFavorites();
            else if (n == 4) showPlaylists();
            else if (n == 5) showCatalogMenu();
            else if (n == 6) showJamendoConfig();
            else if (n == 7) showUrlEntry();
            else showSettings();
        } else if (d == folderList) {
            if (c == SCAN) scanLocalMusic();
            else if (c == SCAN_FOLDER) scanCurrentFolder();
            else if (c == ADD || c == List.SELECT_COMMAND) openFolderSelection();
        } else if (d == trackList) {
            if (c == PLAY || c == List.SELECT_COMMAND) playFrom(library, trackList.getSelectedIndex());
            else if (c == ADD_TO_LIST) addCurrentToPlaylist();
            else if (c == REMOVE) removeSelected(library, trackList, LIBRARY_STORE);
        } else if (d == favoritesList) {
            if (c == PLAY || c == List.SELECT_COMMAND) playFrom(favorites, favoritesList.getSelectedIndex());
            else if (c == REMOVE) removeSelected(favorites, favoritesList, FAVORITES_STORE);
            else if (c == CLEAR) { favorites.removeAllElements(); saveData(); showFavorites(); }
        } else if (d == playlistsList) {
            if (c == NEW_LIST) createPlaylist();
            else if (c == ADD_TO_LIST) addCurrentToPlaylist();
            else if (c == List.SELECT_COMMAND) openPlaylist(playlistsList.getSelectedIndex());
        } else if (d == catalogMenu) {
            int selected = catalogMenu.getSelectedIndex();
            if (c == List.SELECT_COMMAND) {
                if (selected == 0) beginJamendoLoad("recommend", "", "", true);
                else if (selected == 1) beginJamendoLoad("popular", "", "", true);
                else if (selected == 2) beginJamendoLoad("new", "", "", true);
                else if (selected == 3) beginJamendoLoad("genre", "", "rock", true);
                else if (selected == 4) beginJamendoLoad("genre", "", "electronic", true);
                else if (selected == 5) beginJamendoLoad("genre", "", "jazz", true);
                else if (selected == 6) beginJamendoLoad("genre", "", "classical", true);
                else if (selected == 7) beginJamendoLoad("genre", "", "hiphop", true);
                else if (selected == 8) beginJamendoLoad("genre", "", "relaxation", true);
                else if (selected == 9) showSearch();
            }
        } else if (d == jamendoList) {
            int selected = jamendoList.getSelectedIndex();
            if (c == MORE) beginJamendoLoad(jamendoMode, jamendoQuery, jamendoGenre, false);
            else if (c == PLAY || c == List.SELECT_COMMAND) playJamendoTrack(selected);
            else if (c == FAVORITE && selected >= 0 && selected < jamendoUrls.size()) {
                String stream = (String)jamendoUrls.elementAt(selected);
                if (!favorites.contains(stream)) {
                    favorites.addElement(stream);
                    saveVector(FAVORITES_STORE, favorites);
                }
                alert("Избранное", "Добавлено: " + jamendoTitles.elementAt(selected));
            }
        } else if (d == nowForm) {
            if (c == PLAY || c == PAUSE) togglePause();
            else if (c == STOP) { stopPlayer(); showNowPlaying(); }
            else if (c == NEXT) nextTrack();
            else if (c == PREV) previousTrack();
            else if (c == FAVORITE) addCurrentToFavorites();
            if (volumeGauge != null && volume != null) volume.setLevel(volumeGauge.getValue());
            if (seekGauge != null && player != null && duration > 0) {
                try { player.setMediaTime((duration * seekGauge.getValue()) / 100); } catch (Exception e) { }
            }
        }
    }
}