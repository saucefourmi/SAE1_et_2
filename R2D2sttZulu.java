import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class R2D2sttZulu {
    // Mêmes constantes de fréquence et d'alphabet que dans R2D2ttsZulu
    private static final double FMIN = 150.0;
    private static final double FMAX = 3000.0;
    private static final String ALPHABET = "AÀBCÇDEÉÈFGHIJKLMNOPQRSTUVWXYZaàâbcçdeéèêëfgh'" +
            "iîïjklmnoôöpqrstuùvwxyz0123456789.;?";
    private static final double FREQUENCY_STEP = (FMAX - FMIN) / ALPHABET.length();

    // Paramètres de segmentation temporelle (en nombre d'échantillons)
    private static final double SEUIL_SILENCE = 0.05;
    private static final int MIN_ECHANTILLONS_SILENCE_INTER_LETTRES = (int) (0.003 * StdAudio.SAMPLE_RATE); // ~3 ms (132 échantillons)
    private static final int MIN_ECHANTILLONS_ESPACE = (int) (0.025 * StdAudio.SAMPLE_RATE); // ~25 ms (1102 échantillons)
    private static final int MIN_ECHANTILLONS_SON = (int) (0.010 * StdAudio.SAMPLE_RATE); // ~10 ms (441 échantillons)
    private static final int MIN_ECHANTILLONS_PONCTUATION = (int) (0.100 * StdAudio.SAMPLE_RATE);           // 100 ms
    private static final int MIN_ECHANTILLONS_POINT = (int) (0.180 * StdAudio.SAMPLE_RATE);                 // 180 ms
    private static final int MIN_ECHANTILLONS_PONCTUATION_FINALE = (int) (0.300 * StdAudio.SAMPLE_RATE);    // 300 ms (150 ms ponctuation + 200 ms silence final)

    public static void main(String[] args) {
        String fichierWav = null;
        String fichierSortie = null;

        // 1. Analyse des arguments (accepte "exemple.wav" directement ou "-i exemple.wav [-o sortie.txt]")
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-i":
                    if (i + 1 < args.length) {
                        fichierWav = args[++i];
                    } else {
                        System.err.println("Erreur : -i nécessite un nom de fichier .wav.");
                        afficherAide();
                        return;
                    }
                    break;
                case "-o":
                    if (i + 1 < args.length) {
                        fichierSortie = args[++i];
                    } else {
                        System.err.println("Erreur : -o nécessite un nom de fichier texte en sortie.");
                        afficherAide();
                        return;
                    }
                    break;
                case "-h":
                case "--help":
                    afficherAide();
                    return;
                default:
                    if (!args[i].startsWith("-") && fichierWav == null) {
                        fichierWav = args[i];
                    } else {
                        System.err.println("Option inconnue : " + args[i]);
                        afficherAide();
                        return;
                    }
                    break;
            }
        }

        if (fichierWav == null) {
            System.err.println("Erreur : aucun fichier .wav spécifié.");
            afficherAide();
            return;
        }

        // 2. Lecture des échantillons du fichier audio
        double[] echantillons = StdAudio.read(fichierWav);
        if (echantillons == null || echantillons.length == 0) {
            System.err.println("Erreur : impossible de lire le fichier audio ou fichier vide.");
            return;
        }

        // 3. Décodage du signal en texte
        String texteDecode = decoderAudio(echantillons);

        // 4. Affichage et/ou sauvegarde du résultat
        System.out.println("Texte décodé : " + texteDecode);

        if (fichierSortie != null) {
            try {
                Files.writeString(Path.of(fichierSortie), texteDecode, StandardCharsets.UTF_8);
                System.out.println("Texte enregistré dans : " + fichierSortie);
            } catch (IOException e) {
                System.err.println("Erreur lors de l'écriture du fichier : " + e.getMessage());
            }
        }
    }

    /**
     * Découpe le signal audio en segments sonores et silences,
     * puis reconstitue la chaîne de caractères correspondante.
     *
     * @param echantillons le tableau complet des échantillons audio
     * @return le texte décodé
     */
    private static String decoderAudio(double[] echantillons) {
        StringBuilder resultat = new StringBuilder();

        boolean enSon = false;
        int debutSon = 0;
        int debutSilence = 0;
        int compteurSilence = 0;

        for (int i = 0; i < echantillons.length; i++) {
            boolean estSilencieux = Math.abs(echantillons[i]) <= SEUIL_SILENCE;

            if (!enSon) {
                if (!estSilencieux) {
                    int dureeSilence = i - debutSilence;
                    if (resultat.length() > 0) {
                        if (dureeSilence >= MIN_ECHANTILLONS_POINT) {
                            // Silence long (>= 180 ms) : point (ex. 200 ms) ou ponctuation + espace (150 + 50 ms)
                            resultat.append(". ");
                        } else if (dureeSilence >= MIN_ECHANTILLONS_PONCTUATION) {
                            // Silence moyen (100 à 180 ms) : ponctuation type virgule (120 ms ou 150 ms sans espace)
                            resultat.append(", ");
                        } else if (dureeSilence >= MIN_ECHANTILLONS_ESPACE) {
                            // Silence court (25 à 100 ms) : simple espace entre deux mots
                            resultat.append(' ');
                        }
                    }
                    debutSon = i;
                    enSon = true;
                    compteurSilence = 0;
                }
            } else {
                if (estSilencieux) {
                    compteurSilence++;
                    if (compteurSilence >= MIN_ECHANTILLONS_SILENCE_INTER_LETTRES) {
                        int finSon = i - compteurSilence + 1;
                        if (finSon - debutSon >= MIN_ECHANTILLONS_SON) {
                            resultat.append(decoderSegment(echantillons, debutSon, finSon));
                        }
                        enSon = false;
                        debutSilence = finSon;
                    }
                } else {
                    compteurSilence = 0;
                }
            }
        }

        // Gestion de la fin du fichier audio
        if (enSon) {
            int finSon = echantillons.length - compteurSilence;
            if (finSon - debutSon >= MIN_ECHANTILLONS_SON) {
                resultat.append(decoderSegment(echantillons, debutSon, finSon));
            }
        } else if (resultat.length() > 0) {
            int silenceFinal = echantillons.length - debutSilence;
            if (silenceFinal >= MIN_ECHANTILLONS_PONCTUATION_FINALE) {
                resultat.append('.');
            }
        }

        return resultat.toString();
    }

    /**
     * Identifie le caractère de ALPHABET dont la fréquence théorique obtient
     * le meilleur score dans l'intervalle [debut ; fin[.
     *
     * @param echantillons le tableau des échantillons audio
     * @param debut l'indice de début du son
     * @param fin l'indice de fin du son
     * @return le caractère détecté
     */
    private static char decoderSegment(double[] echantillons, int debut, int fin) {
        double meilleurScore = -1.0;
        int meilleurIndex = 0;

        for (int k = 0; k < ALPHABET.length(); k++) {
            double freqCandidate = FMIN + k * FREQUENCY_STEP;
            double score = scoreFrequence(echantillons, debut, fin, freqCandidate);

            if (score > meilleurScore) {
                meilleurScore = score;
                meilleurIndex = k;
            }
        }

        return ALPHABET.charAt(meilleurIndex);
    }

    /**
     * Calcule le score normalisé de présence de la fréquence
     * dans l'intervalle [debut ; fin]
     * du signal audio représenté par le tableau echantillons.
     *
     * @param echantillons le tableau des échantillons audio
     * @param debut l'indice de début de l'intervalle à analyser
     * @param fin l'indice de fin de l'intervalle à analyser
     * @param frequence la fréquence à analyser
     * @return le score de présence de la fréquence dans l'intervalle
     */
    private static double scoreFrequence(double[] echantillons, int debut, int fin, double frequence) {
        double sommeCos = 0.0;
        double sommeSin = 0.0;

        for (int i = debut; i < fin; i++) {
            double t = (i - debut) / (double) StdAudio.SAMPLE_RATE;
            double angle = 2.0 * Math.PI * frequence * t;
            sommeCos += echantillons[i] * Math.cos(angle);
            sommeSin += echantillons[i] * Math.sin(angle);
        }

        return Math.sqrt(sommeCos * sommeCos + sommeSin * sommeSin) / (fin - debut);
    }

    private static void afficherAide() {
        System.out.println("Usage : java R2D2sttZulu <fichier.wav> [-o sortie.txt]");
        System.out.println("   ou : java R2D2sttZulu -i <fichier.wav> [-o sortie.txt]");
    }
}
