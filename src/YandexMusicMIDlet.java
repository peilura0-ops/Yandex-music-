import javax.microedition.midlet.*;
import javax.microedition.lcdui.*;
import javax.microedition.rms.*;
import javax.microedition.media.*;
import javax.microedition.media.control.VolumeControl;
import javax.microedition.io.Connector;
import javax.microedition.io.file.FileConnection;
import javax.microedition.io.file.FileSystemRegistry;
import java.io.*;
import java.util.Enumeration;
import java.util.Vector;

/**
 * Nokia 5730 music player. MIDP 2.0 / CLDC 1.1 + MMAPI + optional JSR-75.
 * Yandex catalog search is delegated to the browser: no unofficial API scraping.
 */
public class YandexMusicMIDlet extends MIDlet implements CommandListener, PlayerListener {
    private Display display;
    private List home;
    private List trackList;
    private List folderList;
    private List favoritesList;
    private List playlistsList;
    private Form nowForm;
    private TextField urlField;
    private Gauge volumeGauge;
    private Gauge seekGauge;
    private String currentUrl = "";
    private String currentTitle = "Нет композиции";
    private String currentFolder = "";
    private Player player;
    private InputStream activeStream;
    private FileConnection activeFile;
    private VolumeControl volume;
    private boolean paused = false;
    private boolean repeat = false;
    private boolean shuffle = false;
    private long duration = -1;
    private Vector library = new Vector();
    private Vector queue = new Vector();
    private Vector favorites = new Vector();
    private Vector playlists = new Vector();
    private int queueIndex = -1;
    private static final String LIBRARY_STORE = "YM_LIBRARY";
    private static final String FAVORITES_STORE = "YM_FAV";
    private static final String PLAYLIST_STORE = "YM_LISTS";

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

    public void startApp() {
        display = Display.getDisplay(this);
        loadData();
        showHome();
    }

    public void pauseApp() { }
    public void destroyApp(boolean unconditional) {
        stopPlayer();
        saveData();
    }

    private void showHome() {
        home = new List("Yandex Music • 5730", List.IMPLICIT);
        home.append("Сейчас играет", null);
        home.append("Моя музыка", null);
        home.append("Папки телефона", null);
        home.append("Избранное", null);
        home.append("Плейлисты", null);
        home.append("Поиск Яндекс Музыки", null);
        home.append("Открыть аудиоссылку", null);
        home.append("Настройки", null);
        home.setCommandListener(this);
        display.setCurrent(home);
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
        try {
            if (currentFolder.length() == 0) {
                Enumeration roots = FileSystemRegistry.listRoots();
                while (roots.hasMoreElements()) {
                    String root = (String)roots.nextElement();
                    entries.addElement("file:///" + root);
                    folderList.append(root, null);
                }
            } else {
                FileConnection dir = (FileConnection)Connector.open(currentFolder, Connector.READ);
                Enumeration names = dir.list();
                while (names.hasMoreElements()) {
                    String name = (String)names.nextElement();
                    String uri = currentFolder + name;
                    entries.addElement(uri);
                    folderList.append(name, null);
                }
                dir.close();
                entries.insertElementAt("..", 0);
                folderList.insert(0, "..", null);
            }
        } catch (Exception e) {
            alert("Доступ к файлам", e.toString() + "\nПроверьте разрешение доступа к памяти.");
        }
        folderEntries = entries;
        folderList.addCommand(ADD);
        folderList.addCommand(BACK);
        folderList.setCommandListener(this);
        display.setCurrent(folderList);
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
            boolean dir = fc.isDirectory();
            fc.close();
            if (dir) {
                currentFolder = uri;
                if (!currentFolder.endsWith("/")) currentFolder += "/";
                showFolderBrowser();
            } else if (isAudio(uri)) {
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

    private void playFrom(Vector source, int index) {
        if (index < 0 || index >= source.size()) return;
        queue = new Vector();
        for (int i = 0; i < source.size(); i++) queue.addElement(source.elementAt(i));
        queueIndex = index;
        playCurrent();
    }

    private void playCurrent() {
        if (queueIndex < 0 || queueIndex >= queue.size()) return;
        currentUrl = (String)queue.elementAt(queueIndex);
        currentTitle = titleFromUri(currentUrl);
        stopPlayer();
        try {
            if (currentUrl.startsWith("file:///")) {
                activeFile = (FileConnection)Connector.open(currentUrl, Connector.READ);
                activeStream = activeFile.openInputStream();
                player = Manager.createPlayer(activeStream, contentType(currentUrl));
            } else {
                player = Manager.createPlayer(currentUrl);
            }
            player.addPlayerListener(this);
            player.realize();
            player.prefetch();
            volume = (VolumeControl)player.getControl("VolumeControl");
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

    private void showNowPlaying() {
        nowForm = new Form("Сейчас играет");
        nowForm.append("♫  " + currentTitle);
        nowForm.append("Состояние: " + (paused ? "пауза" : (player == null ? "остановлено" : "воспроизведение")));
        nowForm.append("Длительность: " + timeText(duration));
        volumeGauge = new Gauge("Громкость", true, 100, volume == null ? 75 : volume.getLevel());
        nowForm.append(volumeGauge);
        seekGauge = new Gauge("Позиция", true, 100, 0);
        nowForm.append(seekGauge);
        nowForm.addCommand(PLAY);
        nowForm.addCommand(PAUSE);
        nowForm.addCommand(PREV);
        nowForm.addCommand(NEXT);
        nowForm.addCommand(STOP);
        nowForm.addCommand(FAVORITE);
        nowForm.addCommand(BACK);
        nowForm.setCommandListener(this);
        display.setCurrent(nowForm);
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
        activeStream = null; activeFile = null; volume = null;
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
        Vector v = loadVector(key);
        List l = makeTrackList((String)playlists.elementAt(index), v);
        l.addCommand(PLAY); l.addCommand(BACK);
        l.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showPlaylists();
                else if (c == PLAY) {
                    List x = (List)d;
                    Vector data = loadVector("YM_PL_" + safeName(x.getTitle()));
                    playFrom(data, x.getSelectedIndex());
                }
            }
        });
        display.setCurrent(l);
    }

    private void showSearch() {
        final TextBox box = new TextBox("Поиск Яндекс Музыки", "", 100, TextField.ANY);
        box.addCommand(SEARCH); box.addCommand(BACK);
        box.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showHome();
                else {
                    String q = box.getString().trim();
                    if (q.length() == 0) { alert("Поиск", "Введите название."); return; }
                    try { platformRequest("https://music.yandex.ru/search?text=" + encode(q)); }
                    catch (Exception e) { alert("Браузер", e.toString()); }
                }
            }
        });
        display.setCurrent(box);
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
        String s = uri.toLowerCase();
        return s.endsWith(".mp3") || s.endsWith(".wav") || s.endsWith(".mid") ||
               s.endsWith(".midi") || s.endsWith(".amr") || s.endsWith(".aac") ||
               s.endsWith(".m4a") || s.endsWith(".3gp") || s.endsWith(".mp4") ||
               s.endsWith(".wma");
    }

    private String contentType(String uri) {
        String s = uri.toLowerCase();
        if (s.endsWith(".mp3")) return "audio/mpeg";
        if (s.endsWith(".wav")) return "audio/x-wav";
        if (s.endsWith(".mid") || s.endsWith(".midi")) return "audio/midi";
        if (s.endsWith(".amr")) return "audio/amr";
        if (s.endsWith(".aac")) return "audio/aac";
        if (s.endsWith(".m4a")) return "audio/mp4";
        if (s.endsWith(".3gp") || s.endsWith(".mp4")) return "video/3gpp";
        return "audio/x-ms-wma";
    }

    private String titleFromUri(String uri) {
        int p = uri.lastIndexOf('/');
        String s = p >= 0 ? uri.substring(p + 1) : uri;
        try { return java.net.URLDecoder.decode(s, "UTF-8"); } catch (Exception e) { return s; }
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
            else if (n == 5) showSearch();
            else if (n == 6) showUrlEntry();
            else showSettings();
        } else if (d == folderList) {
            if (c == ADD || c == List.SELECT_COMMAND) openFolderSelection();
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