// SEYDOU LOONIS; RUICHEK IBTISSEME  C2

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.channels.Pipe.SourceChannel;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;


public class Brouillimg {


    public static void main(String[] args) throws IOException {

            if (args.length < 2) {
                System.err.println("Usage: java Brouillimg <image_claire> <clé> [image_sortie]");
                System.err.println("   Ou: java Brouillimg <image_claire> breakeuc ( pour euclide ) et breakper ( pour pearson)");
                System.exit(1);
            }

            String inPath = args[0];

            BufferedImage inputImage = ImageIO.read(new File(inPath));

            if (inputImage == null) {
                throw new IOException("Format d’image non reconnu: " + inPath);
            }

            final int height = inputImage.getHeight();
            final int width = inputImage.getWidth();
            System.out.println("Dimensions de l'image : " + width + "x" + height);


            // Pré‑calcul des lignes en niveaux de gris pour accélérer le calcul du critère

            int[][] inputImageGL = rgb2gl(inputImage);


            // ajout du choix du mode pour scramble unscramble on stocke le résultat 
            // dans une variable 
            if(args.length >= 2 && args[1].equals("breakeuc")){ //

                String outPath = (args.length >= 3) ? args[2] : "imgcasse.png";

                System.out.println("Tentative de récupération de la clé...");

                long start = System.currentTimeMillis();
                int foundkey = breakKey(inputImage);
                long end = System.currentTimeMillis();

                System.out.println(">>> clé trouvé : " + foundkey);
                System.out.println("temps de calcul : " + (end-start) + "ms");

                // on déchiffre l'image dès que la clé a était trouvé.
                int[] perm2 = generatePermutation(height, foundkey);
                BufferedImage resultImage2 =  unscrambleLines(inputImage, perm2);
                ImageIO.write(resultImage2, "png", new File(outPath));

            }else{

                String outPath = (args.length >= 3) ? args[2] : "out.png";

                // Masque 0x7FFF pour garantir que la clé ne dépasse pas les 15 bits
                int key = Integer.parseInt(args[1]) & 0x7FFF ;

                int[] perm = generatePermutation(height, key);

                String process = (args.length >= 4) ? args[3] : "scramble";
                BufferedImage resultImage;

                if (process.equalsIgnoreCase("unscramble")) {
                    long start = System.currentTimeMillis();
                    resultImage = unscrambleLines(inputImage, perm);
                    long end = System.currentTimeMillis();
                    System.out.println("déchiffement en cours...");
                    System.out.println("Temps prit : " + (end-start) + "ms");

                } else {
                    long start = System.currentTimeMillis();
                    resultImage = scrambleLines(inputImage, perm);
                    long end = System.currentTimeMillis();
                    System.out.println("chiffement en cours...");
                    System.out.println("Temps prit : " + (end-start) + "ms");
                }

                ImageIO.write(resultImage, "png", new File(outPath));
                System.out.println("Image écrite: " + outPath);
            }

        }


    /**
     * Convertit une image RGB en niveaux de gris (GL).
     * @param inputRGB image d'entrée en RGB
     * @return tableau 2D des niveaux de gris (0-255)
     */

    public static int[][] rgb2gl(BufferedImage inputRGB) {

        final int height = inputRGB.getHeight();
        final int width = inputRGB.getWidth();

        int[][] outGL = new int[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = inputRGB.getRGB(x, y);
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                // luminance simple (évite float)
                int gray = (r * 299 + g * 587 + b * 114) / 1000;
                outGL[y][x] = gray;
            }
        }
        return outGL;
    }


    /**
     * Génère une permutation des entiers 0..size-1 en fonction d'une clé.
     * @param size taille de la permutation
     * @param key clé de génération (15 bits)
     * @return tableau de taille 'size' contenant une permutation des entiers 0..size-1
     */

    public static int[] generatePermutation(int size, int key){

       int[] scrambleTable = new int[size];

       // pour chaque ligne de l'image original on calcule ça destination
       for(int i=0; i<size; i ++){
        scrambleTable[i]=scrambledId(i, size, key);
       }
       return scrambleTable;
    }


    /**

     * Mélange les lignes d'une image selon une permutation donnée.
     * @param inputImg image d'entrée
     * @param perm permutation des lignes (taille = hauteur de l'image)
     * @return image de sortie avec les lignes mélangées
     */

    public static BufferedImage scrambleLines(BufferedImage inputImg, int[] perm){

        int width = inputImg.getWidth();
        int height = inputImg.getHeight();

        if (perm.length != height) throw new IllegalArgumentException("Taille d'image <> taille permutation");

        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] lineBuffer = new int[width];
        for (int y = 0; y < height; y++) {
            // on lit la ligne indice y de l'image source 
            inputImg.getRGB(0, y, width, 1, lineBuffer, 0, width);
            // grâçe au tableau de permutation on détermine ou est ce que la ligne va 
            int destinationY = perm[y];
            // on fini par ré-écrire dans l'image de sorti la ou la ligne est sensé aller
            out.setRGB(0, destinationY, width, 1, lineBuffer, 0, width);
        }
        return out;
    }

    /**
    * Démélange les lignes d'une image selon une permutation donnée.
    * (Opération inverse de scrambleLines)
    * @param inputImg image brouillée
    * @param perm permutation qui a été utilisée pour brouiller
    * @return image claire (reconstituée)
    */
    
    public static BufferedImage unscrambleLines(BufferedImage inputImg, int[] perm) {
        int width = inputImg.getWidth();
        int height = inputImg.getHeight();

        // on refait comme pour la fonction scrambleLines on vérifie la taille pour éviter les erreurs
        if (perm.length != height){
            throw new IllegalArgumentException("Taille d'image <> taille permutation");
        }
        // on créer une image de sortie qui sera l'image déchiffré 
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

        // on stock une ligne dans un tableau temporairement
        int[] lineBuffer = new int[width];

        // on parcourt chaque ligne "y" que l'on re-assemble pour revoir l'image mais
        // déchiffré
            for (int y = 0; y < height; y++){
            // L'indice ou se trouve actuellement la ligne y danss l'image brouillé 
            int srcY = perm[y];
            // on lit l'endroit ou la ligne à était mélangé (sourceY)
            inputImg.getRGB(0, srcY, width, 1, lineBuffer, 0, width);
            // on écrit dans sa place d'origine dans l'image vide qu'on a créer 
            out.setRGB(0, y, width, 1, lineBuffer, 0, width);
        }

        return out;

    }

    /**

     * Renvoie la position de la ligne id dans l'image brouillée.
     * @param id  indice de la ligne dans l'image claire (0..size-1)
     * @param size nombre total de lignes dans l'image
     * @param key clé de brouillage (15 bits)
     * @return indice de la ligne dans l'image brouillée (0..size-1)
     */

    public static int scrambledId(int id, int size, int key) {
        // on extrait les 7 bit de poids faible
        int s = key & 0x7F;
        // on extrait les 8 bits de poids fort 
        int r = (key >> 7) & 0xFF;
        // on applique la formule.
        long calcul = (r + (2L * s + 1) * id) % size;
        return (int) calcul;

    }

    // on implémente la méthode pour breack une clé avec la solution d'euclide 
    // tout d'abord on va comparer deux lignes d'un tableau d'entier

    /**
     * Calcule la distance euclidienne entre deux lignes de l'image qu'on à qui est chiffrée
     * @param line1 une ligne présente dans l'image brouillé 
     * @param line2 une ligne différentes à la line1 de l'image brouillé
     * @return la différence entre deux lignes de l'image
     */

    public static double euclideanDistance(int[] line1, int[] line2){
        double sumSq = 0.0; // correspond à la somme des carrée de (xi-yi)
        
        // on commence par parcourrir chaque pixel de la ligne de l'image en s'arrêtant à la longueur de line1
        for (int i = 0; i<line1.length; i+=5){ // on avance de 5 en 5 pour aller 2 fois plus vite dans la recherche du déchiffrement 
            // (x1-y1)
            double diff = line1[i] - line2[i];
            // on calcul le carré et on l'ajoute à sumSq
            sumSq += diff * diff;
        }
        // on fini par retourner la somme sans la racine carré de la formule donné pour rapidifié le calcul
        return sumSq;
    }

    /**
     * On prend l'image complète soit un tableau en 2D et un tableau de permtation 
     * que l'on veut tester 
     * @param imagGL l'image chiffrer 
     * @param perm le tableu de permutation que l'on veut essayer 
     * @param limit c'est le minScore retrouver par la fonction break key permettant de fixer
     * une limite ou la fonction scoreEuclidiant s'arrêtera ( optimisation n°3)
     * @return le score qu'on obtient pour chaque comparaison au total
     */

    public static double scoreEuclidean(int[][] imageGL, int[] perm, double limit){ 
        
        double totalScore = 0.0;
        int height = imageGL.length;

        // ces deux variable serve à défifinir ou notre analyse de l'image va se porter 
        // ici sur le milieu de l'image chiffrer pour rendre plus rapide la recherche de la clé

        // On compare chaque ligne y avec la ligne suivant y+1,
        // On s'arrête à height -1 pour ne pas dépasser le tableau

        for (int y=0; y<height - 1; y++){
            // On regarde les ligne donné par le tableau de permutation.
            // C'est pour simuler le déchiffrement
            int indexLigneA = perm[y];
            int indexLigneB = perm[y+1];

            // on récupère les deux lignes complète 
            int[] lineA = imageGL[indexLigneA];
            int[] lineB = imageGL[indexLigneB];

            // on ajoute leur distance au score total 
            totalScore += euclideanDistance(lineA, lineB);

            // Si le score actuel dépasse le meilleur score connu (limit), on arrête tout de suite (return).
            // Dans breakKey, cette limite diminue à chaque fois qu'on trouve une meilleure clé,
            // ce qui rend le filtre de plus en plus sévère et le programme de plus en plus rapide.
            if (totalScore > limit){
                return Double.MAX_VALUE;
            }

        }
        return totalScore;
    }
    

    /**
     * Cette fonction prend l'image chiffrer et teste tout, 
     * @param encryptedImg l'image chiffrer 
     * @return la meuilleur des clé trouvé pour déchiffrer l'image
     */

    public static int breakKey(BufferedImage encryptedImg){
        // on converti en niveau de gris 
        int [][] imageGL = rgb2gl(encryptedImg);
        int height = encryptedImg.getHeight();

        int bestKey = -1; // la meilleur clé par défaut 
        double minScore = Double.MAX_VALUE; // le meulleur score en commencent très haut 

        // on teste toute les clés de 0 à 32767 équivalent à 2^15-1
        for (int k=0; k<32768;k++){

            // on génère la permutation
            int[] currentPerm = generatePermutation(height, k);
            // on calcule le score de cette clé en envoyant le minScore obtenu
            double currentScore = scoreEuclidean(imageGL, currentPerm, minScore);


            // si ce score est plus petit que notre record actuel, c'est la nouvelle meilleur clé.
            if (currentScore < minScore){
                minScore = currentScore;
                bestKey = k;
            }
        }
        return bestKey; // on renvoie la meilleur clé trouvé 
    }

}


