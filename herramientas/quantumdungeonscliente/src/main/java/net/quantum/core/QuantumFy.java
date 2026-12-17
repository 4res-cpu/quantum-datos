package net.quantum.core;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.sound.v1.FabricSoundInstance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.OggAudioStream;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * Reproductor de QuantumFly en el cliente. Recibe del servidor qué suena (protocolo quantumfy v9) y lo toca:
 * música de Minecraft ("mc:" + id del sonido) o enlaces directos a un .ogg. Avisa al servidor cuando la canción termina.
 */
public final class QuantumFy {
    private QuantumFy() {}

    public record Play(int op, int seq, String url, String title, long positionMs, boolean paused, long durationMs, String context, int maxBytes, int maxSeconds, int volume) implements CustomPayload {
        public static final Id<Play> ID = new Id<>(Identifier.of("quantumphone", "quantumfy_v9"));
        public static final PacketCodec<RegistryByteBuf, Play> CODEC = PacketCodec.of((p, b) -> {
            b.writeVarInt(p.op); b.writeVarInt(p.seq); b.writeString(corta(p.url, 1024), 1024); b.writeString(corta(p.title, 128), 128);
            b.writeVarLong(Math.max(0, p.positionMs)); b.writeBoolean(p.paused); b.writeVarLong(Math.max(0, p.durationMs)); b.writeString(corta(p.context, 64), 64);
            b.writeVarInt(Math.max(0, p.maxBytes)); b.writeVarInt(Math.max(0, p.maxSeconds)); b.writeInt(p.volume);
        }, b -> new Play(b.readVarInt(), b.readVarInt(), b.readString(1024), b.readString(128), b.readVarLong(), b.readBoolean(), b.readVarLong(), b.readString(64), b.readVarInt(), b.readVarInt(), b.readInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Estado(int seq, int state, long durationMs, boolean live, String title, String message, int volume) implements CustomPayload {
        public static final Id<Estado> ID = new Id<>(Identifier.of("quantumphone", "quantumfy_status_v9"));
        public static final PacketCodec<RegistryByteBuf, Estado> CODEC = PacketCodec.of((p, b) -> {
            b.writeVarInt(p.seq); b.writeVarInt(p.state); b.writeVarLong(Math.max(0, p.durationMs)); b.writeBoolean(p.live);
            b.writeString(corta(p.title, 128), 128); b.writeString(corta(p.message, 128), 128); b.writeVarInt(Math.max(0, Math.min(100, p.volume)));
        }, b -> new Estado(b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readBoolean(), b.readString(128), b.readString(128), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    static String corta(String s, int n) { return s == null ? "" : s.length() > n ? s.substring(0, n) : s; }

    /** estados que se mandan al servidor */
    static final int SONANDO = 1, TERMINO = 2, ERROR = 3;
    static final Identifier STREAM = Identifier.of("quantumdungeonscliente", "quantumfy");
    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();

    static Cancion actual;
    static int seqActual = -1;
    static String urlActual = "";
    static boolean pausado;
    static int volumen = 70;
    static int ticks;

    public static void iniciar() {
        QuantumCore.s2c(Play.ID, Play.CODEC);
        QuantumCore.c2s(Estado.ID, Estado.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Play.ID, (p, ctx) -> ctx.client().execute(() -> recibir(p)));
    }

    static void recibir(Play p) {
        switch (p.op()) {
            case 1 -> parar();
            case 2 -> {
                volumen = Math.max(0, Math.min(100, volumen + p.volume()));
                if (actual != null) actual.vol();
                aviso("§7QuantumFly · volumen " + volumen + "%");
                estado(SONANDO, "");
            }
            default -> {
                boolean misma = p.seq() == seqActual && p.url().equals(urlActual);
                if (p.paused()) { detener(); seqActual = p.seq(); urlActual = p.url(); pausado = true; return; }
                if (misma && !pausado && actual != null && !actual.isDone()) return; // ya suena
                detener();
                seqActual = p.seq(); urlActual = p.url(); pausado = false;
                tocar(p);
            }
        }
    }

    static void tocar(Play p) {
        String url = p.url(), titulo = p.title().isBlank() ? "Canción" : p.title();
        int seq = p.seq();
        if (url.startsWith("mc:")) {
            Identifier id = Identifier.tryParse(url.substring(3));
            if (id == null) { estado(ERROR, "Esa canción no existe."); return; }
            empezar(new Cancion(SoundEvent.of(id), null, 0), titulo);
            return;
        }
        if (!url.matches("https?://\\S+")) { estado(ERROR, "Enlace no válido."); return; }
        long pos = p.positionMs(); int max = p.maxBytes() > 0 ? p.maxBytes() : 32 << 20;
        aviso("§7QuantumFly · cargando §f" + titulo);
        CompletableFuture.supplyAsync(() -> descargar(url, max)).whenComplete((datos, err) -> MinecraftClient.getInstance().execute(() -> {
            if (seq != seqActual || pausado) return; // cambió mientras cargaba
            if (err != null || datos == null) { estado(ERROR, mensaje(err)); return; }
            empezar(new Cancion(SoundEvent.of(STREAM), datos, pos), titulo);
        }));
    }

    static String mensaje(Throwable e) {
        Throwable c = e; while (c != null && c.getCause() != null && c != c.getCause()) c = c.getCause();
        String m = c == null ? null : c.getMessage();
        return m == null || m.isBlank() ? "No se pudo cargar la canción." : m;
    }

    static byte[] descargar(String url, int max) {
        try {
            HttpRequest rq = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(25)).header("User-Agent", "QuantumFly").GET().build();
            HttpResponse<InputStream> rs = HTTP.send(rq, HttpResponse.BodyHandlers.ofInputStream());
            if (rs.statusCode() / 100 != 2) throw new IllegalStateException("El enlace respondió " + rs.statusCode() + ".");
            String tipo = rs.headers().firstValue("content-type").orElse("").toLowerCase();
            if (tipo.startsWith("text/html")) throw new IllegalStateException("Ese enlace es una página, no un audio. Usa un enlace directo a un .ogg.");
            try (InputStream in = rs.body()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384]; int n;
                while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); if (out.size() > max) throw new IllegalStateException("La canción es demasiado grande."); }
                byte[] d = out.toByteArray();
                if (d.length < 4 || d[0] != 'O' || d[1] != 'g' || d[2] != 'g' || d[3] != 'S') throw new IllegalStateException("Solo se pueden reproducir enlaces directos a archivos .ogg.");
                return d;
            }
        } catch (RuntimeException e) { throw e; }
        catch (Exception e) { throw new IllegalStateException("No se pudo descargar la canción.", e); }
    }

    static void empezar(Cancion c, String titulo) {
        MinecraftClient mc = MinecraftClient.getInstance();
        actual = c;
        mc.getMusicTracker().stop();
        mc.getSoundManager().play(c);
        aviso("§d♪ §f" + titulo);
        estado(SONANDO, "");
    }

    /** para el sonido sin olvidar la pista (pausa o cambio de canción) */
    static void detener() {
        if (actual != null) { actual.parado = true; actual.terminar(); MinecraftClient.getInstance().getSoundManager().stop(actual); }
        actual = null;
    }

    static void parar() { detener(); seqActual = -1; urlActual = ""; pausado = false; }

    static void estado(int st, String msg) {
        if (seqActual < 0 || !ClientPlayNetworking.canSend(Estado.ID)) return;
        ClientPlayNetworking.send(new Estado(seqActual, st, 0, false, "", msg == null ? "" : msg, volumen));
    }

    static void aviso(String s) {
        var mc = MinecraftClient.getInstance();
        if (mc.inGameHud != null) mc.inGameHud.setOverlayMessage(Text.literal(s), false);
    }

    /** cada tick: detecta el final de la canción y mantiene callada la música de fondo de Minecraft */
    public static void tick(MinecraftClient mc) {
        Cancion c = actual;
        if (c == null) return;
        ticks++;
        var sm = mc.getSoundManager();
        boolean suena = sm.isPlaying(c);
        if (suena) c.empezo = true;
        if (ticks % 40 == 0 && suena) mc.getMusicTracker().stop();
        if (c.parado) return;
        if (c.empezo && !suena) { actual = null; estado(TERMINO, ""); }
        else if (!c.empezo && ++c.espera > 20 * 20) { actual = null; estado(ERROR, "No se pudo reproducir la canción."); }
    }

    public static void desconectar() { detener(); seqActual = -1; urlActual = ""; pausado = false; }

    /** Sonido no posicional en la categoría de discos; los .ogg descargados se tocan como stream propio. */
    static final class Cancion extends MovingSoundInstance {
        final byte[] datos; final long saltoMs;
        boolean empezo, parado; int espera;

        Cancion(SoundEvent ev, byte[] datos, long saltoMs) {
            super(ev, SoundCategory.RECORDS, SoundInstance.createRandom());
            this.datos = datos; this.saltoMs = Math.max(0, saltoMs);
            this.relative = true; this.attenuationType = SoundInstance.AttenuationType.NONE;
            this.x = 0; this.y = 0; this.z = 0; this.repeat = false;
            vol();
        }
        void vol() { this.volume = Math.max(0.0001f, volumen / 100f); }
        void terminar() { setDone(); }
        @Override public void tick() { vol(); }
        @Override public boolean shouldAlwaysPlay() { return true; }

        @Override public CompletableFuture<AudioStream> getAudioStream(SoundLoader loader, Identifier id, boolean repeatInstantly) {
            if (datos == null) return loader.loadStreamed(id, repeatInstantly);
            return CompletableFuture.supplyAsync(() -> {
                try {
                    OggAudioStream s = new OggAudioStream(new ByteArrayInputStream(datos));
                    if (saltoMs > 1000) {  // unirse a mitad de canción (fiestas) o reanudar tras la pausa
                        var f = s.getFormat();
                        long bytes = (long) (f.getSampleRate() * f.getFrameSize() * (saltoMs / 1000.0));
                        while (bytes > 0) {
                            ByteBuffer b = s.read((int) Math.min(65536, bytes));
                            if (b == null || !b.hasRemaining()) break;
                            bytes -= b.remaining();
                        }
                    }
                    return (AudioStream) s;
                } catch (Exception e) { throw new IllegalStateException("Audio no válido", e); }
            }, net.minecraft.util.Util.getMainWorkerExecutor());
        }
    }
}
