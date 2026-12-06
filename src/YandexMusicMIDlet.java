import javax.microedition.midlet.*;
import javax.microedition.lcdui.*;
import javax.microedition.rms.*;
import javax.microedition.media.*;
import java.util.Vector;

/** Java ME music companion for Nokia 5730. No DRM/auth bypass or catalog scraping. */
public class YandexMusicMIDlet extends MIDlet implements CommandListener {
    private Display display;
    private List home;
    private Form searchForm, playerForm;
    private TextField searchField, urlField;
    private String currentUrl = "";
    private String currentTitle = "Нет композиции";
    private Player player;
    private boolean paused;
    private long pausePosition = 0;
    private static final String STORE = "YM5730";
    private static final Command BACK = new Command("Назад", Command.BACK, 1);
    private static final Command PLAY = new Command("Играть", Command.OK, 1);
    private static final Command STOP = new Command("Стоп", Command.STOP, 2);
    private static final Command SAVE = new Command("В избранное", Command.SCREEN, 2);
    private static final Command SEARCH = new Command("Найти", Command.OK, 1);
    private static final Command CLEAR = new Command("Очистить", Command.SCREEN, 3);

    public void startApp() { display = Display.getDisplay(this); showHome(); }
    public void pauseApp() { }
    public void destroyApp(boolean unconditional) { stopPlayer(); }

    private void showHome() {
        home = new List("Яндекс Музыка", List.IMPLICIT);
        home.append("Сейчас играет", null);
        home.append("Поиск в каталоге", null);
        home.append("Моя музыка", null);
        home.append("Поток по ссылке", null);
        home.append("Настройки", null);
        home.append("О программе", null);
        home.setCommandListener(this);
        display.setCurrent(home);
    }

    private void showSearch() {
        searchForm = new Form("Поиск музыки");
        searchField = new TextField("Исполнитель или трек:", "", 100, TextField.ANY);
        searchForm.append(searchField);
        searchForm.append("Результаты откроются в браузере телефона.");
        searchForm.addCommand(SEARCH); searchForm.addCommand(BACK);
        searchForm.setCommandListener(this); display.setCurrent(searchForm);
    }

    private void showPlayer() {
        playerForm = new Form("Плеер");
        playerForm.append("♪  " + currentTitle);
        playerForm.append("Адрес: " + (currentUrl.length() > 0 ? currentUrl : "не задан"));
        playerForm.append(paused ? "Состояние: пауза" : (player == null ? "Состояние: ожидание" : "Состояние: играет"));
        playerForm.addCommand(PLAY); playerForm.addCommand(STOP);
        playerForm.addCommand(SAVE); playerForm.addCommand(BACK);
        playerForm.setCommandListener(this); display.setCurrent(playerForm);
    }

    private void showUrlEntry() {
        Form f = new Form("Открыть аудиопоток");
        urlField = new TextField("Прямая HTTP/HTTPS-ссылка:", currentUrl, 220, TextField.URL);
        f.append(urlField);
        f.append("Введите прямой адрес аудиофайла или потока, доступного телефону.");
        f.addCommand(PLAY); f.addCommand(BACK);
        f.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showHome();
                else if (c == PLAY) {
                    currentUrl = urlField.getString().trim();
                    if (currentUrl.length() == 0) { alert("Нет ссылки", "Введите адрес аудиопотока."); return; }
                    currentTitle = titleFromUrl(currentUrl);
                    startStream(currentUrl);
                }
            }
        });
        display.setCurrent(f);
    }

    private void startStream(String url) {
        stopPlayer();
        try {
            player = Manager.createPlayer(url);
            player.realize(); player.prefetch(); player.start();
            paused = false; pausePosition = 0; showPlayer();
        } catch (Exception e) {
            player = null;
            alert("Не удалось открыть поток", e.toString() + "\nПроверьте ссылку, интернет и поддержку формата телефоном.");
        }
    }

    private void togglePlayback() {
        if (player == null) {
            if (currentUrl.length() > 0) startStream(currentUrl); else showUrlEntry();
            return;
        }
        try {
            if (paused) { player.setMediaTime(pausePosition); player.start(); paused = false; }
            else { pausePosition = player.getMediaTime(); player.stop(); paused = true; }
            showPlayer();
        } catch (Exception e) { alert("Ошибка плеера", e.toString()); }
    }

    private void stopPlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception e) { }
            try { player.deallocate(); } catch (Exception e) { }
            try { player.close(); } catch (Exception e) { }
            player = null;
        }
        paused = false;
        pausePosition = 0;
    }

    private void showFavorites() {
        final Vector items = readFavorites();
        List list = new List("Моя музыка", List.IMPLICIT);
        if (items.size() == 0) list.append("Пока пусто", null);
        for (int i = 0; i < items.size(); i++) list.append(titleFromUrl((String)items.elementAt(i)), null);
        list.addCommand(BACK); list.addCommand(CLEAR);
        list.setCommandListener(new CommandListener() {
            public void commandAction(Command c, Displayable d) {
                if (c == BACK) showHome();
                else if (c == CLEAR) { clearFavorites(); showFavorites(); }
                else if (c == List.SELECT_COMMAND && items.size() > 0) {
                    int n = ((List)d).getSelectedIndex();
                    if (n >= 0 && n < items.size()) {
                        currentUrl = (String)items.elementAt(n);
                        currentTitle = titleFromUrl(currentUrl);
                        startStream(currentUrl);
                    }
                }
            }
        });
        display.setCurrent(list);
    }

    private void saveFavorite() {
        if (currentUrl.length() == 0) { alert("Избранное", "Сначала откройте аудиопоток."); return; }
        try {
            RecordStore rs = RecordStore.openRecordStore(STORE, true);
            byte[] b = currentUrl.getBytes("UTF-8");
            boolean found = false;
            RecordEnumeration en = rs.enumerateRecords(null, null, false);
            while (en.hasNextElement()) {
                byte[] old = rs.getRecord(en.nextRecordId());
                if (new String(old, "UTF-8").equals(currentUrl)) found = true;
            }
            en.destroy();
            if (!found) rs.addRecord(b, 0, b.length);
            rs.closeRecordStore();
            alert("Избранное", found ? "Ссылка уже сохранена." : "Ссылка добавлена.");
        } catch (Exception e) { alert("Ошибка сохранения", e.toString()); }
    }

    private Vector readFavorites() {
        Vector v = new Vector();
        try {
            RecordStore rs = RecordStore.openRecordStore(STORE, true);
            RecordEnumeration en = rs.enumerateRecords(null, null, false);
            while (en.hasNextElement()) v.addElement(new String(rs.getRecord(en.nextRecordId()), "UTF-8"));
            en.destroy(); rs.closeRecordStore();
        } catch (Exception e) { }
        return v;
    }

    private void clearFavorites() {
        try { RecordStore.deleteRecordStore(STORE); } catch (Exception e) { }
    }

    private void openYandexSearch() {
        String q = searchField.getString().trim();
        if (q.length() == 0) { alert("Поиск", "Введите название трека или исполнителя."); return; }
        try { platformRequest("https://music.yandex.ru/search?text=" + encode(q)); }
        catch (Exception e) { alert("Браузер", e.toString()); }
    }

    private String encode(String s) {
        StringBuffer b = new StringBuffer();
        for (int i=0; i<s.length(); i++) {
            char c=s.charAt(i);
            if ((c>='a'&&c<='z')||(c>='A'&&c<='Z')||(c>='0'&&c<='9')||c=='-'||c=='_'||c=='.') b.append(c);
            else if (c==' ') b.append("%20");
            else {
                try {
                    byte[] a=String.valueOf(c).getBytes("UTF-8");
                    for(int j=0;j<a.length;j++){int n=a[j]&255;b.append('%');b.append("0123456789ABCDEF".charAt(n>>4));b.append("0123456789ABCDEF".charAt(n&15));}
                } catch(Exception e) { }
            }
        }
        return b.toString();
    }

    private String titleFromUrl(String s) {
        int p=s.lastIndexOf('/');
        return p>=0 && p<s.length()-1 ? s.substring(p+1) : "Аудиопоток";
    }

    private void alert(String title, String message) {
        Alert a=new Alert(title,message,null,AlertType.INFO);
        a.setTimeout(4000); display.setCurrent(a);
    }

    public void commandAction(Command c, Displayable d) {
        if (c == BACK) { showHome(); return; }
        if (d == home) {
            int n=home.getSelectedIndex();
            if(n==0) showPlayer();
            else if(n==1) showSearch();
            else if(n==2) showFavorites();
            else if(n==3) showUrlEntry();
            else if(n==4) {
                Form f=new Form("Настройки");
                f.append("Оформление: стандартные списки и формы Java ME.\nИзбранное: память RMS телефона.\nЗвук: MMAPI (JSR-135).\nПоддержка форматов зависит от прошивки.");
                f.addCommand(BACK); f.setCommandListener(this); display.setCurrent(f);
            } else alert("О программе","Yandex Music для Nokia 5730. Java ME / MIDP 2.0.");
        } else if (d == searchForm && c == SEARCH) openYandexSearch();
        else if (d == playerForm) {
            if(c==PLAY) togglePlayback();
            else if(c==STOP) { stopPlayer(); showPlayer(); }
            else if(c==SAVE) saveFavorite();
        }
    }
}