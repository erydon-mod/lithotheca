package com.oliver.lithotheca.catalogue;

import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The six placeable items from Botanikos 0.1.11. Topiary sizes are placement states of the same item. */
public final class BotanikosCatalogue {
    public static final String SOURCE = "botanikos";

    private record Plant(String species, String form, String group) {}

    private static final Map<String, Plant> PLANTS = Map.of(
            "mowed_lawn",          new Plant("Grass", "Lawn", "Lawns"),
            "mowed_lawn_layer",    new Plant("Grass", "Lawn Layer", "Lawns"),
            "box_edging",          new Plant("Boxwood", "Hedge", "Hedges"),
            "yew_hedge",           new Plant("Yew", "Hedge", "Hedges"),
            "topiary_ball_buxus",  new Plant("Boxwood", "Topiary Ball", "Topiary"),
            "topiary_ball_yew",    new Plant("Yew", "Topiary Ball", "Topiary")
    );

    private BotanikosCatalogue() {}

    public static boolean isGardenPlant(Identifier id) {
        return SOURCE.equals(id.getNamespace()) && PLANTS.containsKey(id.getPath());
    }

    static CatalogueClassifier.Facts classify(String path, List<String> aliases) {
        Plant plant = PLANTS.get(path);
        if (plant == null) return null;
        List<String> terms = new ArrayList<>(aliases);
        terms.add("plants flora vegetation garden landscaping");
        switch (plant.species()) {
            case "Grass" -> terms.add("grass turf mown mowed lawn lawns mowing stripes striped directional");
            case "Boxwood" -> terms.add("buxus boxwood box evergreen broadleaf clipped shrub shrubs foliage");
            case "Yew" -> terms.add("taxus yew evergreen conifer needles clipped shrub shrubs foliage");
        }
        switch (plant.form()) {
            case "Lawn" -> terms.add("full block");
            case "Lawn Layer" -> terms.add("layer layered layers");
            case "Hedge" -> terms.add("hedges hedgerow edging border parterre stacked");
            case "Topiary Ball" -> terms.add("topiary topiaries ball balls round sphere small medium large");
        }
        return new CatalogueClassifier.Facts(plant.species(), CatalogueClassifier.UNKNOWN,
                plant.form(), plant.group(), List.copyOf(terms));
    }
}
