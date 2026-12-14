package drawguess.serveur;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Mots à dessiner : un seul mot par entrée (le trait d'union est permis). */
final class Mots {
    private Mots() {
    }

    private static final List<String> LISTE = Arrays.asList(
        // Maison et objets
        "maison", "chaise", "table", "lampe", "fenêtre", "porte", "escalier", "lit", "horloge", "miroir",
        "parapluie", "lunettes", "clé", "bougie", "ciseaux", "marteau", "échelle", "téléphone", "ordinateur",
        "télévision", "valise", "sac", "chapeau", "chaussure", "chaussette", "cravate", "couronne", "bague",
        "cadeau", "ballon", "guitare", "piano", "tambour", "trompette", "appareil-photo", "casque", "robot",
        // Nature
        "soleil", "lune", "étoile", "nuage", "pluie", "neige", "arc-en-ciel", "montagne", "volcan", "île",
        "plage", "vague", "rivière", "cascade", "arbre", "fleur", "cactus", "palmier", "feuille", "champignon",
        "désert", "forêt", "éclair", "tornade",
        // Animaux
        "chat", "chien", "poisson", "oiseau", "cheval", "vache", "mouton", "cochon", "lapin", "souris",
        "serpent", "tortue", "escargot", "papillon", "abeille", "araignée", "girafe", "éléphant", "lion",
        "singe", "pingouin", "requin", "baleine", "pieuvre", "dromadaire", "hibou", "grenouille", "crocodile",
        // Nourriture
        "pomme", "banane", "fraise", "pastèque", "citron", "carotte", "tomate", "pizza", "gâteau", "glace",
        "croissant", "fromage", "œuf", "sandwich", "frites", "théière", "tajine", "couscous", "biscuit",
        // Transports et lieux
        "voiture", "vélo", "moto", "bus", "train", "avion", "bateau", "fusée", "hélicoptère", "camion",
        "tracteur", "taxi", "pont", "phare", "château", "tente", "école", "hôpital", "mosquée", "stade",
        // Divers
        "fantôme", "sorcière", "pirate", "dragon", "sirène", "roi", "clown", "médaille", "trophée",
        "drapeau", "boussole", "carte", "loupe", "aimant", "ampoule", "batterie", "puzzle", "dé",
        "football", "basket", "tennis", "piscine", "parachute", "bonhomme-de-neige", "épouvantail"
    );

    /** Tire n mots différents au hasard. */
    static List<String> tirer(int n) {
        List<String> copie = new ArrayList<>(LISTE);
        Collections.shuffle(copie);
        return new ArrayList<>(copie.subList(0, n));
    }
}
