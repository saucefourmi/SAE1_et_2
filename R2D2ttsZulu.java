import java.awt.Color;
import java.awt.Font;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.Scanner;

public class R2D2ttsZulu {
    private static final double FMIN = 150.0;
    private static final double FMAX = 3000.0;
    private static final String ALPHABET = "AÀBCÇDEÉÈFGHIJKLMNOPQRSTUVWXYZaàâbcçdeéèêëfgh'" +
            "iîïjklmnoôöpqrstuùvwxyz0123456789.;?";
    private static final double FREQUENCY_STEP = (FMAX - FMIN) / ALPHABET.length();
    private static final String VOYELLES = "AÀEÉÈIOUYaàâeéèiîïoôuùy";
    private static final String PONCTUATION = ",;:.?!";
    private static final int DUREE_VOYELLE_MS = 100;
    private static final int DUREE_CONSONNE_CHIFFRE_MS = 50;
    private static final int PAUSE_ENTRE_LETTRES_MS = 5;
    private static final int DUREE_ESPACE_MS = 50;
    private static final int DUREE_PONCTUATION_MS = 150;
    private static final int DUREE_SILENCE_FINAL_MS = 200;

    public static void main(String[] args) {
        String fichierEntree = null;
        String fichierWav = null;
        boolean jouerSon = true;
        boolean afficherAnimation = true;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-f") && i + 1 < args.length) {
                fichierEntree = args[i + 1];
                i++;
            } else if (args[i].equals("-o") && i + 1 < args.length) {
                fichierWav = args[i + 1];
                i++;
            } else if (args[i].equals("-noplay")) {
                jouerSon = false;
            } else if (args[i].equals("-noanim")) {
                afficherAnimation = false;
            } else if (args[i].equals("-h") || args[i].equals("--help")) {
                aide();
                return;
            }
        }
        String texte = "";
        if (fichierEntree != null) {
            texte = lireFichierTexte(fichierEntree);
            if (texte == null) {
                return;
            }
        } else {
            Scanner clavier = new Scanner(System.in);
            System.out.println("Entrez le texte que R2D2 doit prononcer :");
            texte = clavier.nextLine();
            clavier.close();
        }

        if (fichierWav != null) {
            double[] signalComplet = sonDuTexte(texte);
            StdAudio.save(fichierWav, signalComplet);
            System.out.println("Fichier audio enregistré : " + fichierWav);
        }

        if (jouerSon) {
            if (afficherAnimation) {
                lireEtAnimer(texte);
            } else {
                double[] signalComplet = sonDuTexte(texte);
                StdAudio.play(signalComplet);
            }
        }
    }

    /**
     * Traduit la chaine fournie en entrée en
     * un tableau d'échantillons représentant le signal audio
     * @param texte le texte à lire
     * @return le tableau des échantillons du signal audio
     */
    private static double[] sonDuTexte(String texte) {
        int dureeTotaleMs = dureeDuTexteMs(texte);
        int tailleMax = (int) ((dureeTotaleMs / 1000.0) * StdAudio.SAMPLE_RATE) + texte.length() + 10;
        double[] signalTotal = new double[tailleMax];
        int position = 0;

        for (int i = 0; i < texte.length(); i++) {
            char symbole = texte.charAt(i);
            if (dureeSymboleMs(symbole) > 0) {
                double[] echantillonsSymbole = sonDuSymbole(symbole);
                for (int j = 0; j < echantillonsSymbole.length; j++) {
                    signalTotal[position] = echantillonsSymbole[j];
                    position++;
                }
                double[] pause = sinus(0, PAUSE_ENTRE_LETTRES_MS);
                for (int j = 0; j < pause.length; j++) {
                    signalTotal[position] = pause[j];
                    position++;
                }
            }
        }

        double[] silenceFinal = sinus(0, DUREE_SILENCE_FINAL_MS);
        for (int j = 0; j < silenceFinal.length; j++) {
            signalTotal[position] = silenceFinal[j];
            position++;
        }

        double[] resultat = new double[position];
        for (int i = 0; i < position; i++) {
            resultat[i] = signalTotal[i];
        }
        return signalTotal;
    }

    /**
     * Génère le signal audio associé à un symbole 'prononçable'
     * @param symbole
     * @return le tableau des échantillons du signal audio
     */
    private static double[] sonDuSymbole(char symbole) {
        double freq = frequence(symbole);
        int duree = dureeSymboleMs(symbole);
        return sinus(freq, duree);
    }

    /**
     * Calcule la durée audio du symbole en paramètre
     * @param symbole
     * @return durée en ms
     */
    private static int dureeSymboleMs(char symbole) {
        if (symbole == ' ') {
            return DUREE_ESPACE_MS;
        }
        if (PONCTUATION.indexOf(symbole) != -1) {
            return DUREE_PONCTUATION_MS;
        }
        if (VOYELLES.indexOf(symbole) != -1) {
            return DUREE_VOYELLE_MS;
        }
        if (ALPHABET.indexOf(symbole) != -1) {
            return DUREE_CONSONNE_CHIFFRE_MS;
        }
        return 0;
    }

    /**
     * Calcule la durée audio du texte en paramètre
     * @param texte
     * @return durée en ms
     */
    private static int dureeDuTexteMs(String texte) {
        int dureeTotale = 0;
        for (int i = 0; i < texte.length(); i++) {
            int duree = dureeSymboleMs(texte.charAt(i));
            if (duree > 0) {
                dureeTotale += duree + PAUSE_ENTRE_LETTRES_MS;
            }
        }
        dureeTotale += DUREE_SILENCE_FINAL_MS;
        return dureeTotale;
    }

    /**
     * Calcule la fréquence de la sinusoïde associée au symbole
     * en paramètre.
     * @param symbole
     * @return fréquence associée au symbole, 0 si pas prononçable.
     */
    private static double frequence(char symbole) {
        if (symbole == ' ' || PONCTUATION.indexOf(symbole) != -1) {
            return 0.0;
        }
        int index = ALPHABET.indexOf(symbole);
        if (index == -1) {
            return 0.0;
        }
        return FMIN + index * FREQUENCY_STEP;
    }

    /**
     * Génère un signal sinusoïdal pur
     * @param frequence
     * @param dureeMs
     * @return tableau des échantillons
     */
    private static double[] sinus(double frequence, int dureeMs) {
        int nbEchantillons = (int) ((dureeMs / 1000.0) * StdAudio.SAMPLE_RATE);
        double[] echantillons = new double[nbEchantillons];
        double amplitude = 1.0;

        for (int i = 0; i < nbEchantillons; i++) {
            echantillons[i] = amplitude * Math.sin(2.0 * Math.PI * frequence * i / StdAudio.SAMPLE_RATE);
        }
        return echantillons;
    }

    /****************************
     * Méthodes complémentaires *
     ****************************/

    /**
     * Lit l'intégralité d'un fichier texte et retourne son contenu.
     * @param cheminFichier
     * @return contenu du fichier
     */
    private static String lireFichierTexte(String cheminFichier) {
        String contenu = "";
        try {
            Scanner lecteur = new Scanner(new File(cheminFichier), "UTF-8");
            while (lecteur.hasNextLine()) {
                contenu += lecteur.nextLine() + " ";
            }
            lecteur.close();
        } catch (FileNotFoundException e) {
            System.out.println("Erreur : impossible d'ouvrir le fichier " + cheminFichier);
            return null;
        }
        return contenu;
    }

    /**
     * Affiche les options disponibles en ligne de commande.
     */
    private static void aide() {
        System.out.println("Utilisation : java R2D2ttsZulu [options]");
        System.out.println("  -f <fichier>  : Lit le texte depuis un fichier .txt");
        System.out.println("  -o <fichier>  : Enregistre le son dans un fichier .wav");
        System.out.println("  -noplay       : Ne joue pas le son sur les haut-parleurs");
        System.out.println("  -noanim       : Désactive l'animation graphique StdDraw");
    }

    /*************************************
     * Méthodes pour l'animation de R2D2 *
     *************************************/

    // Couleur du sol sableux (partagée entre le décor et l'effacement des sous-titres)
    private static final Color COULEUR_SABLE = new Color(176, 122, 74);

    /**
     * Initialise la fenêtre, dessine le décor et R2D2 une seule fois,
     * puis met uniquement à jour son œil et les sous-titres pendant la lecture.
     */
    private static void lireEtAnimer(String texte) {
        StdDraw.setCanvasSize(800, 600);
        StdDraw.setXscale(0, 100);
        StdDraw.setYscale(0, 100);
        StdDraw.enableDoubleBuffering();

        // 1. On dessine l'arrière-plan et R2D2 une seule fois au départ
        dessinerDecorEtR2D2();

        double[] pauseEntreLettres = sinus(0, PAUSE_ENTRE_LETTRES_MS);

        for (int i = 0; i < texte.length(); i++) {
            char symbole = texte.charAt(i);
            if (dureeSymboleMs(symbole) > 0) {
                double freq = frequence(symbole);

                // 2. Mise à jour uniquement de l'œil et des sous-titres
                animerOeilEtTexte(freq, symbole, texte, i);
                StdDraw.show();

                // 3. Lecture du son synchronisée
                StdAudio.play(sonDuSymbole(symbole));
                StdAudio.play(pauseEntreLettres);
            }
        }

        // Remise de l'œil au repos à la fin
        animerOeilEtTexte(0, ' ', texte, texte.length());
        StdDraw.show();
    }

    /**
     * Dessine le paysage complet de Tatooine puis R2D2 au premier plan.
     */
    private static void dessinerDecorEtR2D2() {
        dessinerCielTatooine();
        dessinerSoleilsJumeaux();
        dessinerDunesEtSol();
        dessinerR2D2Statique();
    }

    /**
     * Dessine un dégradé du bleu nuit au orange crépusculaire + quelques étoiles.
     */
    private static void dessinerCielTatooine() {
        int nbBandes = 75;
        double yMin = 28.0;
        double hauteurBande = (100.0 - yMin) / nbBandes;

        for (int i = 0; i < nbBandes; i++) {
            double ratio = (double) i / nbBandes; // 0 en bas (horizon), 1 en haut (espace)

            // Interpolation linéaire entre orange (230, 115, 55) et bleu nuit (14, 18, 48)
            int r = (int) (230 + ratio * (14 - 230));
            int g = (int) (115 + ratio * (18 - 115));
            int b = (int) (55  + ratio * (48 - 55));

            StdDraw.setPenColor(new Color(r, g, b));
            double yCentre = yMin + (i + 0.5) * hauteurBande;
            StdDraw.filledRectangle(50, yCentre, 50, hauteurBande / 2.0 + 0.1);
        }

        // Petites étoiles dans la partie haute du ciel
        StdDraw.setPenColor(new Color(255, 250, 225, 200));
        for (int i = 0; i < 45; i++) {
            double x = Math.random() * 100;
            double y = 66 + Math.random() * 32;
            double rayon = 0.15 + Math.random() * 0.2;
            StdDraw.filledCircle(x, y, rayon);
        }
    }

    /**
     * Dessine les deux soleils iconiques de Tatooine avec un effet de halo lumineux.
     */
    private static void dessinerSoleilsJumeaux() {
        // Grand soleil doré à gauche
        StdDraw.setPenColor(new Color(255, 195, 80, 40));
        StdDraw.filledCircle(15, 57, 9.5);
        StdDraw.setPenColor(new Color(255, 215, 110, 80));
        StdDraw.filledCircle(15, 57, 6.8);
        StdDraw.setPenColor(new Color(255, 245, 200));
        StdDraw.filledCircle(15, 57, 4.5);

        // Second soleil plus petit et plus rougeâtre juste en dessous
        StdDraw.setPenColor(new Color(255, 110, 50, 45));
        StdDraw.filledCircle(23, 46, 5.2);
        StdDraw.setPenColor(new Color(255, 150, 75));
        StdDraw.filledCircle(23, 46, 2.6);
    }

    /**
     * Dessine les dunes à l'horizon, un évaporateur d'humidité et le sol désertique.
     */
    private static void dessinerDunesEtSol() {
        // 1. Dunes lointaines (ombre mauve/brun)
        double[] xDunesFond = {0, 0, 18, 38, 62, 82, 100, 100};
        double[] yDunesFond = {28, 36, 40, 34, 39, 35, 38, 28};
        StdDraw.setPenColor(new Color(95, 55, 58));
        StdDraw.filledPolygon(xDunesFond, yDunesFond);

        // 2. Dunes intermédiaires (ocre foncé)
        double[] xDunesMilieu = {0, 0, 25, 50, 75, 100, 100};
        double[] yDunesMilieu = {28, 32, 35, 31, 34, 31, 28};
        StdDraw.setPenColor(new Color(142, 90, 56));
        StdDraw.filledPolygon(xDunesMilieu, yDunesMilieu);

        // 3. Silhouette d'un évaporateur d'humidité Star Wars à droite (x = 85)
        StdDraw.setPenColor(new Color(70, 40, 32));
        StdDraw.filledRectangle(85, 37, 0.7, 7);     // Mât principal
        StdDraw.filledRectangle(85, 33, 1.4, 2.5);   // Base
        StdDraw.filledRectangle(85, 41, 1.8, 0.4);   // Ailettes
        StdDraw.filledRectangle(85, 45, 0.15, 2.5);  // Antenne

        // 4. Sol désertique au premier plan
        StdDraw.setPenColor(COULEUR_SABLE);
        StdDraw.filledRectangle(50, 14.5, 50, 14.5);

        // Ligne d'horizon douce
        StdDraw.setPenColor(new Color(196, 142, 90));
        StdDraw.filledRectangle(50, 29, 50, 0.3);

        // 5. Ombre portée sous R2D2 pour l'ancrer dans le décor
        StdDraw.setPenColor(new Color(85, 52, 26, 110));
        StdDraw.filledEllipse(50, 25.5, 23, 2.0);
    }

    /**
     * Dessine le corps fixe de R2D2.
     */
    private static void dessinerR2D2Statique() {
        // Corps et dôme blancs
        StdDraw.setPenColor(new Color(245, 247, 252));
        StdDraw.filledCircle(50, 62, 14);         // Dôme (tête)
        StdDraw.filledRectangle(50, 46, 14, 16);  // Cylindre (corps)

        // Jambes et pieds
        StdDraw.filledRectangle(33, 42, 3, 14);   // Jambe gauche
        StdDraw.filledRectangle(33, 27, 5, 2);    // Pied gauche
        StdDraw.filledRectangle(67, 42, 3, 14);   // Jambe droite
        StdDraw.filledRectangle(67, 27, 5, 2);    // Pied droit
        StdDraw.filledRectangle(50, 28, 4, 2);    // Pied central

        // Décorations bleues
        StdDraw.setPenColor(new Color(30, 100, 200));
        StdDraw.filledRectangle(50, 64, 13.8, 1.5); // Bande bleue du dôme
        StdDraw.filledRectangle(50, 69, 3.5, 3);    // Support de l'œil
        StdDraw.filledRectangle(50, 54, 9, 1.5);    // Grille haute
        StdDraw.filledRectangle(50, 49, 9, 1.5);    // Grille basse
        StdDraw.filledRectangle(50, 40, 3, 5);      // Panneau central
    }

    /**
     * Efface et redessine uniquement l'œil de R2D2 ainsi que les sous-titres colorés.
     */
    private static void animerOeilEtTexte(double freq, char symbole, String texte, int indexCourant) {
        // 1. On repeint le support bleu de l'œil pour effacer l'ancien cercle
        StdDraw.setPenColor(new Color(30, 100, 200));
        StdDraw.filledRectangle(50, 69, 3.5, 3);

        // 2. On dessine le nouvel œil selon la fréquence
        if (freq > 0) {
            StdDraw.setPenColor(Color.RED);
            double ratio = (freq - FMIN) / (FMAX - FMIN);
            double rayonOeil = 1.2 + ratio * 1.4;
            StdDraw.filledCircle(50, 69, rayonOeil);
        } else {
            StdDraw.setPenColor(Color.DARK_GRAY);
            StdDraw.filledCircle(50, 69, 1.2);
        }

        // 3. On efface la zone du bas avec la couleur du sable (raccord invisible)
        StdDraw.setPenColor(COULEUR_SABLE);
        StdDraw.filledRectangle(50, 11.5, 50, 11.5);

        // Si le texte est entièrement lu, on s'arrête là pour laisser le décor propre
        if (indexCourant >= texte.length()) {
            return;
        }

        // 4. Indication de la fréquence au-dessus du bandeau
        StdDraw.setFont(new Font("Monospaced", Font.BOLD, 16));
        StdDraw.setPenColor(new Color(45, 25, 10));
        if (freq > 0) {
            StdDraw.text(50, 18.5, "Symbole : '" + symbole + "'  (" + (int) freq + " Hz)");
        } else {
            StdDraw.text(50, 18.5, "Silence / Pause");
        }

        // 5. Bandeau sombre pour faire ressortir les sous-titres
        StdDraw.setPenColor(new Color(22, 18, 28, 230));
        StdDraw.filledRectangle(50, 10, 44, 4.5);
        StdDraw.setPenColor(new Color(235, 175, 95));
        StdDraw.rectangle(50, 10, 44, 4.5);

        // 6. Affichage lettre par lettre avec coloration dynamique
        int rayonFenetre = 18;
        int debut = Math.max(0, indexCourant - rayonFenetre);
        int fin = Math.min(texte.length(), indexCourant + rayonFenetre + 1);
        int nbCaracteres = fin - debut;

        double espacement = 2.1;
        double xDepart = 50.0 - ((nbCaracteres - 1) * espacement) / 2.0;

        StdDraw.setFont(new Font("Monospaced", Font.BOLD, 20));

        for (int k = debut; k < fin; k++) {
            double x = xDepart + (k - debut) * espacement;

            if (k < indexCourant) {
                StdDraw.setPenColor(new Color(150, 155, 170)); // Déjà lu
            } else if (k == indexCourant) {
                StdDraw.setPenColor(Color.YELLOW);             // En cours de lecture
                StdDraw.filledRectangle(x, 7.2, 0.8, 0.25);
            } else {
                StdDraw.setPenColor(Color.WHITE);              // À venir
            }

            StdDraw.text(x, 10.2, String.valueOf(texte.charAt(k)));
        }
    }
}