package view;

import java.io.InputStream;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;

/** Reproduz um clique curto nas teclas numéricas, sem bloquear a interface. */
final class SomTecla implements AutoCloseable {
    private final Clip clip;

    SomTecla() {
        Clip carregado = null;
        try (InputStream recurso = SomTecla.class.getResourceAsStream("/sons/tecla.wav")) {
            if (recurso == null) {
                throw new IllegalStateException("O arquivo de som da tecla não foi encontrado");
            }
            try (AudioInputStream audio = AudioSystem.getAudioInputStream(recurso)) {
                carregado = AudioSystem.getClip();
                carregado.open(audio);
            }
        } catch (Exception e) {
            if (carregado != null) {
                carregado.close();
                carregado = null;
            }
            System.err.println("Som das teclas indisponível: " + e.getMessage());
        }
        clip = carregado;
    }

    void tocar() {
        if (clip == null) {
            return;
        }
        if (clip.isRunning()) {
            clip.stop();
        }
        clip.setFramePosition(0);
        clip.start();
    }

    @Override
    public void close() {
        if (clip != null) {
            clip.close();
        }
    }
}
