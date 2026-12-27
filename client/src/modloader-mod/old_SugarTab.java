/**
 * From 1.3 on Forge finds SugarTabFml, and must not take mod_SugarTab for a second mod. It reads the names of the classes
 * in their order, twice, and takes a class with such a name for a mod when it is right below BaseMod or below a class that
 * it saw to be one. With two between them it would have to read them three times.
 */
abstract class old_SugarTab extends older_SugarTab {
}
