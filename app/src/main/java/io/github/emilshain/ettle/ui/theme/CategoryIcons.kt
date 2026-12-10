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
    private val Fallback = Symbols.PaymentsFilled

    private val icons: Map<String, ImageVector> = mapOf(
        "Uncategorized/General" to Symbols.PaymentsFilled,
        "Uncategorized/Payment" to Symbols.PaymentsFilled,

        "Entertainment/Entertainment" to Symbols.ConfirmationNumberFilled,
        "Entertainment/Games" to Symbols.CasinoFilled,
        "Entertainment/Movies" to Symbols.MovieFilled,
        "Entertainment/Music" to Symbols.MusicNoteFilled,
        "Entertainment/Sports" to Symbols.FitnessCenterFilled,

        "Food and Drink/Food and Drink" to Symbols.RestaurantFilled,
        "Food and Drink/Dining Out" to Symbols.MenuBookFilled,
        "Food and Drink/Groceries" to Symbols.ShoppingCartFilled,
        "Food and Drink/Liquor" to Symbols.WineBarFilled,

        "Home/Home" to Symbols.HomeFilled,
        "Home/Electronics" to Symbols.PowerFilled,
        "Home/Furniture" to Symbols.ChairFilled,
        "Home/Household Supplies" to Symbols.LightFilled,
        "Home/Maintenance" to Symbols.BuildFilled,
        "Home/Mortgage" to Symbols.AccountBalanceFilled,
        "Home/Pets" to Symbols.PetsFilled,
        "Home/Rent" to Symbols.KeyFilled,
        "Home/Services" to Symbols.HandymanFilled,

        "Life/Childcare" to Symbols.ChildFriendlyFilled,
        "Life/Clothing" to Symbols.CheckroomFilled,
        "Life/Donation" to Symbols.PanToolFilled,
        "Life/Education" to Symbols.LibraryBooksFilled,
        "Life/Gifts" to Symbols.CardGiftcardFilled,
        "Life/Insurance" to Symbols.AccountBalanceFilled,
        "Life/Medical Expenses" to Symbols.MedicalServicesFilled,
        "Life/Taxes" to Symbols.PaymentsFilled,

        "Transportation/Transportation" to Symbols.DirectionsBusFilled,
        "Transportation/Bicycle" to Symbols.DirectionsBikeFilled,
        "Transportation/Bus/Train" to Symbols.TramFilled,
        "Transportation/Car" to Symbols.DirectionsCarFilled,
        "Transportation/Gas/Fuel" to Symbols.LocalGasStationFilled,
        "Transportation/Hotel" to Symbols.HotelFilled,
        "Transportation/Parking" to Symbols.LocalParkingFilled,
        "Transportation/Plane" to Symbols.FlightFilled,
        "Transportation/Taxi" to Symbols.LocalTaxiFilled,

        "Utilities/Utilities" to Symbols.PaymentsFilled,
        "Utilities/Cleaning" to Symbols.AutoAwesomeFilled,
        "Utilities/Electricity" to Symbols.BoltFilled,
        "Utilities/Heat/Gas" to Symbols.ThermostatFilled,
        "Utilities/Trash" to Symbols.DeleteOutline,
        "Utilities/TV/Phone/Internet" to Symbols.PhoneFilled,
        "Utilities/Water" to Symbols.WaterDropFilled,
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
