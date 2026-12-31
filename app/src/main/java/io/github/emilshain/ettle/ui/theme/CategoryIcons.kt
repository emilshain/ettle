package io.github.emilshain.ettle.ui.theme

import io.github.emilshain.ettle.ui.theme.Symbols.DeleteOutline
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.emilshain.ettle.data.model.ExpenseCategory

/**
 * The glyph that stands for an expense category.
 *
 * The web app maps every category to a Lucide glyph, and the reference maps those to SF Symbols,
 * keyed the same way — `"<grouping>/<name>"`. This is that map with the Material icons chosen in
 * the audit, so the three products agree glyph for glyph on what a taxi or a bag of groceries
 * looks like. A category the server adds later falls through to the banknote.
 */
object CategoryIcons {

    /** What the web app falls back to, and so do we. */
    private val Fallback = Symbols.PaymentsOutlined

    private val icons: Map<String, ImageVector> = mapOf(
        "Uncategorized/General" to Symbols.PaymentsOutlined,
        "Uncategorized/Payment" to Symbols.PaymentsOutlined,

        "Entertainment/Entertainment" to Symbols.ConfirmationNumberOutlined,
        "Entertainment/Games" to Symbols.CasinoOutlined,
        "Entertainment/Movies" to Symbols.MovieOutlined,
        "Entertainment/Music" to Symbols.MusicNoteOutlined,
        "Entertainment/Sports" to Symbols.FitnessCenterOutlined,

        "Food and Drink/Food and Drink" to Symbols.RestaurantOutlined,
        "Food and Drink/Dining Out" to Symbols.MenuBookOutlined,
        "Food and Drink/Groceries" to Symbols.ShoppingCartOutlined,
        "Food and Drink/Liquor" to Symbols.WineBarOutlined,

        "Home/Home" to Symbols.HomeOutlined,
        "Home/Electronics" to Symbols.PowerOutlined,
        "Home/Furniture" to Symbols.ChairOutlined,
        "Home/Household Supplies" to Symbols.LightOutlined,
        "Home/Maintenance" to Symbols.BuildOutlined,
        "Home/Mortgage" to Symbols.AccountBalanceOutlined,
        "Home/Pets" to Symbols.PetsOutlined,
        "Home/Rent" to Symbols.KeyOutlined,
        "Home/Services" to Symbols.HandymanOutlined,

        "Life/Childcare" to Symbols.ChildFriendlyOutlined,
        "Life/Clothing" to Symbols.CheckroomOutlined,
        "Life/Donation" to Symbols.PanToolOutlined,
        "Life/Education" to Symbols.LibraryBooksOutlined,
        "Life/Gifts" to Symbols.CardGiftcardOutlined,
        "Life/Insurance" to Symbols.AccountBalanceOutlined,
        "Life/Medical Expenses" to Symbols.MedicalServicesOutlined,
        "Life/Taxes" to Symbols.PaymentsOutlined,

        "Transportation/Transportation" to Symbols.DirectionsBusOutlined,
        "Transportation/Bicycle" to Symbols.DirectionsBikeOutlined,
        "Transportation/Bus/Train" to Symbols.TramOutlined,
        "Transportation/Car" to Symbols.DirectionsCarOutlined,
        "Transportation/Gas/Fuel" to Symbols.LocalGasStationOutlined,
        "Transportation/Hotel" to Symbols.HotelOutlined,
        "Transportation/Parking" to Symbols.LocalParkingOutlined,
        "Transportation/Plane" to Symbols.FlightOutlined,
        "Transportation/Taxi" to Symbols.LocalTaxiOutlined,

        "Utilities/Utilities" to Symbols.PaymentsOutlined,
        "Utilities/Cleaning" to Symbols.AutoAwesomeOutlined,
        "Utilities/Electricity" to Symbols.BoltOutlined,
        "Utilities/Heat/Gas" to Symbols.ThermostatOutlined,
        "Utilities/Trash" to Symbols.DeleteOutline,
        "Utilities/TV/Phone/Internet" to Symbols.PhoneOutlined,
        "Utilities/Water" to Symbols.WaterDropOutlined,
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
}
