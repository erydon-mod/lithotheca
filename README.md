# ERYDON Lithotheca

Lithotheca is a Creative block picker and extended hotbar for Minecraft 1.20.1 on Fabric. It works as a companion mod. ERYDON, Themelios, Daedalon, and other installed block mods appear in the catalogue.

## Install

Use Java 17 or newer, Fabric Loader 0.16.10 or newer and Fabric API 0.92.11+1.20.1 or a later build for Minecraft 1.20.1. Put Lithotheca and Fabric API in the instance's `mods` folder. For multiplayer extra slots, install both on the server too. Use the same Lithotheca version on both sides.

Mod Menu is optional. It lets you choose between zero and eighteen extra slots. Axiom and the other ERYDON Collection mods are optional.

[Release notes and support](CHANGELOG.md)

## Using the picker

- Open Lithotheca using the plaque above the Creative inventory tabs or press the remappable **L** key. Press it again to close. Click Search or use **Ctrl+F** to type. The original default **B** moves to **L** once when upgrading.
- Browse with **Match**, **Nearby**, **Browse**, or **Hotbar**. Results group related types together, with the closest matches and direct search words first. **Shapes** is selected on opening, with **Textures** beside it on the right.
- In **Hotbar**, choose a block from a normal or extra slot to find related blocks across the catalogue. With an empty cursor, click the slot edge to leave the stack in place, or click the centre to pick it up as well. Putting it back keeps its matches on screen. Switch between **Shapes** and **Textures** or search within those matches.
- Click a filter and type to find one of its values. Use the small cross beside a filter to clear it. The main search keeps your words as you change filters or modes and shows matches in the new view. Reopening the picker restores its default filters.
- In **Match → Textures**, a Hewn Glacium Block shows its Glacium finishes first, then weaves containing Glacium, then Hewn Blocks in other stones. Slopes and arches keep their geometry and style when changing stones. Choose a single material or clear the material filter to change this selection.
- In **Match → Shapes**, aim at an ERYDON column to find Daedalon capitals in the same stone and finish immediately after it. Capitals lead back to their shafts, Georgian coping leads to finials, and fountain basins lead to the plinths they accept. Search **plinth** or **fountain** to find both parts of a tiered fountain. For designs that span different Conquest categories, a filter marked **+ matching parts** includes the pieces from that design. Picking the filter value yourself makes it exact.
- Aim at a Daedalon **Entasis Column** to see its six compatible Standard capitals in **Shapes**. In **Textures**, its fresh and aged versions appear together, followed by the same column in other stones. Choose a material to see that stone’s two entasis shafts, or broaden **Shape** to **Column** to include other shafts. Its foot forms automatically when placed.
- Choose **Botanikos** under **Source**, or aim at one of its garden blocks. **Forms** keeps the plant species, so Boxwood Hedge leads to the boxwood topiary ball. **Species** keeps the form, so the same hedge leads to Yew Hedge. Search and **Colour** narrow either selection. Each topiary species has one item for all three sizes.
- Use **Colour** to find blocks by their visible colours. A block can appear under several swatches. For example, Conquest’s Wisteria Blossoms appear under Green, Purple and Pink, while its plain leaves appear under Green. The dropdown only offers colours found in the current selection.
- Choose **Conquest Reforged** under **Source** to browse by **Category**, **Material**, **Finish**, and **Colour**. Under **Trees and Plants** you can combine a plant group such as flowers or ferns with a colour. The main search can narrow this further to a particular plant.
- When matching finishes in Conquest or an installed profile, the active pivot shows which form it is holding. Click it again to include other forms. The ERYDON-family view keeps its separate **Shape** filter.
- Base stone labels show the active Honed, Polished, or Ganosis finish from ERYDON. A shared filter lists each finish present in its current results. Base finish is used when the owning finish information is unavailable.
- Left-click a result to hold one block on the cursor. Clicking a hotbar slot swaps its contents with the held stack. Adding or replacing a stack makes that slot active. Click anywhere outside the hotbar to discard the held stack. You can also drag a block onto a slot.
- Find Daedalon's Olympian Statue Swap Medallions under **Swap Medallion**, or search for **swap**. Matching an Olympian statue also offers its medallion. ERYDON's black, white, bronze and silver covers are grouped under **Surface Cover**.
- Scroll through one continuous hotbar that scales to show every slot. Mod Menu lets you choose between zero and eighteen extra slots. Extra slots are real per-player storage. Install Lithotheca on the server as well for multiplayer storage.
- In the world, middle-click selects a matching stack or fills the first empty slot across the extended bar. When the bar is full, Pick Block follows vanilla's replacement rule and puts the displaced stack in the main inventory if there is space.
- In Creative inventory, the extra slots beside the plaque use the normal cursor to pick up, place, split, or distribute stacks. Pick up a stack and use the Creative trash slot to delete it.

The local catalogue caches stable block information for each source. An absent mod stays in the cache and disappears from picker results until it returns. Hide duplicates keeps the ERYDON result when Themelios supplies the same catalogue entry. Inferred third-party matches remain individually selectable.

Use **Profiles** in the picker to check for a shared profile for an installed mod. Apply a matching profile, paste an install code from the website, or import a `.lithotheca.json` file. Remove a profile from the same panel to restore the usual grouping. **Export block list** saves the actual block items in your instance for the website's profile editor.

Mod Menu shows the full Lithotheca name on a static plaque. The picker and Creative toolbar animate the plaque and show the name in text if the animation is unavailable. Lithotheca uses ERYDON's installed marble and font assets when available.

## Development

Use Java 17 and the included Gradle wrapper. Compile and run the inventory, cache, and mixin tests with:

```powershell
.\gradlew.bat compileJava processResources test
```

If the working folder is synced by OneDrive, use `-PlithothecaBuildDir=<local output path>` to keep generated files in a separate local directory. The project is ready to import into IntelliJ as a Gradle project.

Set `LITHOTHECA_TEST_MODS` to a directory containing one Fabric 1.20.1 JAR each for ERYDON, Daedalon and Themelios to replay the catalogue checks. Add Botanikos to check lawn and topiary colours and Conquest Reforged 1.7.0 for the Conquest colour tests. These tests read the files without starting a game. To exercise the Axiom hotbar hooks, set `LITHOTHECA_TEST_AXIOM` to a test classpath containing Axiom, its client API, Lattice and Mixin Constraints, already remapped by Loom for Yarn 1.20.1 build 10. Separate the file paths with a semicolon on Windows or a colon on Linux and macOS. These files are used only by the test runtime.

## In-game checks for the draft

- Use a disposable Creative world. Try zero and eighteen extra slots, drag one block into an empty slot, scroll across both ends, place it, and reload the world.
- Select an extra slot, open chat and the slash-command field in turn, and check that the full hotbar and held stack stay visible while typing.
- Select the first or last extra slot, then open and close Creative inventory with E. Check that you are still holding the same block and that the vanilla and extra slots keep their contents.
- Try REI, JEI, and EMI separately. Check their search fields, recipe navigation, and wheel handling.
- With Creative inventory open, type a word containing L in its search field and REI or EMI's search field. Check that the shortcut works again after leaving the field.
- With Axiom, scroll across the join between the first and last hotbar slots in both directions and check that the builder slot is included. Try its editor, context menu, flight-speed control, saved hotbars, and pick block.
- With an Axiom Builder Tool selected, open Lithotheca and click a hotbar slot edge. Closing the picker should return to the Builder Tool. Open it again and put a block in slot 10. Closing should now equip the block in slot 10. Typing in a focused search field or using an Axiom control bound to L should still work.

## Licence

ERYDON Lithotheca is by Oliver and uses [Oliver's Minecraft Mods Restricted License 1.0](LICENSE). The [third-party notices](THIRD_PARTY_NOTICES.md) cover the plaque lettering and Gradle wrapper.
