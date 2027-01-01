package io.github.emilshain.ettle.ui.theme

import androidx.compose.ui.graphics.vector.ImageVector
import io.github.emilshain.ettle.data.model.ExpenseCategory

/**
 * The glyph that stands for an expense category.
 *
 * The web app maps every category to a Lucide glyph, and the reference maps those to SF Symbols,
 * keyed the same way — `"<grouping>/<name>"`. This is that map with the closest Material Symbols
 * 1.5 outlined glyph chosen for each, so the three products agree glyph for glyph on what a taxi
 * or a bag of groceries looks like. A category the server adds later falls through to the
 * banknote.
 *
 * The monthly chart's grouping view uses [groupIcon] instead: the web app draws one glyph for
 * each group, such as a helping hand for Life rather than one of Life's children categories.
 */
object CategoryIcons {

    /** What the web app falls back to, and so do we. */
    private val Fallback = Symbols.PaymentsOutlined

    private val icons: Map<String, ImageVector> = mapOf(
        "Uncategorized/General" to Symbols.PaymentsOutlined,
        "Uncategorized/Payment" to Symbols.PaymentsOutlined,

        "Entertainment/Entertainment" to Symbols.AttractionsOutlined,
        "Entertainment/Games" to Symbols.CasinoOutlined,
        "Entertainment/Movies" to Symbols.MovieOutlined,
        "Entertainment/Music" to Symbols.MusicNoteOutlined,
        "Entertainment/Sports" to Symbols.FitnessCenterOutlined,

        "Food and Drink/Food and Drink" to Symbols.RestaurantOutlined,
        "Food and Drink/Dining Out" to Symbols.LocalBarOutlined,
        "Food and Drink/Groceries" to Symbols.ShoppingCartOutlined,
        "Food and Drink/Liquor" to Symbols.WineBarOutlined,

        "Home/Home" to Symbols.HomeOutlined,
        "Home/Electronics" to Symbols.PowerOutlined,
        "Home/Furniture" to Symbols.ChairOutlined,
        "Home/Household Supplies" to Symbols.TableLampOutlined,
        "Home/Maintenance" to Symbols.BuildOutlined,
        "Home/Mortgage" to Symbols.AccountBalanceOutlined,
        "Home/Pets" to Symbols.PetsOutlined,
        "Home/Rent" to Symbols.SavingsOutlined,
        "Home/Services" to Symbols.BuildOutlined,

        "Life/Childcare" to Symbols.ChildCareOutlined,
        "Life/Clothing" to Symbols.ApparelOutlined,
        "Life/Donation" to Symbols.VolunteerActivismOutlined,
        "Life/Education" to Symbols.LibraryBooksOutlined,
        "Life/Gifts" to Symbols.FeaturedSeasonalAndGiftsOutlined,
        "Life/Insurance" to Symbols.AccountBalanceOutlined,
        "Life/Medical Expenses" to Symbols.StethoscopeOutlined,
        "Life/Taxes" to Symbols.PaymentsOutlined,

        "Transportation/Transportation" to Symbols.DirectionsBusOutlined,
        "Transportation/Bicycle" to Symbols.DirectionsBikeOutlined,
        "Transportation/Bus/Train" to Symbols.TrainOutlined,
        "Transportation/Car" to Symbols.DirectionsCarOutlined,
        "Transportation/Gas/Fuel" to Symbols.LocalGasStationOutlined,
        "Transportation/Hotel" to Symbols.HotelOutlined,
        "Transportation/Parking" to Symbols.ParkingMeterOutlined,
        "Transportation/Plane" to Symbols.FlightOutlined,
        "Transportation/Taxi" to Symbols.LocalTaxiOutlined,

        "Utilities/Utilities" to Symbols.PaymentsOutlined,
        "Utilities/Cleaning" to Symbols.InkEraserOutlined,
        "Utilities/Electricity" to Symbols.ElectricalServicesOutlined,
        "Utilities/Heat/Gas" to Symbols.ThermostatOutlined,
        "Utilities/Trash" to Symbols.DeleteOutline,
        "Utilities/TV/Phone/Internet" to Symbols.PhoneOutlined,
        "Utilities/Water" to Symbols.LocalDrinkOutlined,
    )

    /** The glyph the web app's chart draws for a group, keyed by the group's name. */
    private val groupIcons: Map<String, ImageVector> = mapOf(
        "Entertainment" to Symbols.AttractionsOutlined,
        "Food and Drink" to Symbols.RestaurantOutlined,
        "Home" to Symbols.HomeOutlined,
        "Life" to Symbols.VolunteerActivismOutlined,
        "Transportation" to Symbols.DirectionsBusOutlined,
        "Utilities" to Symbols.ElectricalServicesOutlined,
    )

    /**
     * The glyph for a category, or the banknote when the server sends none.
     *
     * Several category *names* contain a slash of their own ("Bus/Train", "Gas/Fuel"), which is
     * why this is a flat string key rather than a pair.
     */
    fun icon(category: ExpenseCategory?): ImageVector {
        if (category == null) return Fallback
        return icons["${category.grouping}/${category.name}"] ?: Fallback
    }

    /** The glyph for a chart group, or the banknote for a group the web app does not name. */
    fun groupIcon(grouping: String): ImageVector = groupIcons[grouping] ?: Fallback
}
