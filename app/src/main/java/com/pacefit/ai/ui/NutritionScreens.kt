package com.pacefit.ai.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.data.FoodItemEntity
import com.pacefit.ai.data.FoodWithPortions
import com.pacefit.ai.data.MealEntryEntity
import com.pacefit.ai.domain.FoodCatalogData
import com.pacefit.ai.domain.FoodSearch
import com.pacefit.ai.domain.MealType
import com.pacefit.ai.domain.Nutrients
import com.pacefit.ai.domain.NutritionCalculator
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceFilterChip as FilterChip
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.theme.PaceColors
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** PF-008: comidas y bebidas locales. Todo ocurre en el teléfono, sin internet ni IA. */
@OptIn(ExperimentalCoroutinesApi::class)
class NutritionViewModel(application: Application) : AndroidViewModel(application) {
    private val repository get() = getApplication<PaceFitApplication>().foodRepository
    private val mutableMessage = MutableStateFlow<String?>(null)
    val message = mutableMessage.asStateFlow()

    val foods = repository.foods()
        .catch { error ->
            if (error is CancellationException) throw error
            mutableMessage.value = "No se pudo abrir el catálogo local de alimentos."
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val mutableDay = MutableStateFlow(LocalDate.now())
    val day = mutableDay.asStateFlow()
    val meals = mutableDay.flatMapLatest { date ->
        val zone = ZoneId.systemDefault()
        repository.meals(date.atStartOfDay(zone).toInstant().toEpochMilli(),
            date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun shiftDay(days: Long) = mutableDay.update { current ->
        val next = current.plusDays(days)
        if (next.isAfter(LocalDate.now())) current else next // no se registran comidas futuras
    }

    fun dismissMessage() { mutableMessage.value = null }

    fun save(editing: MealEntryEntity?, food: FoodItemEntity, type: MealType, grams: Double, portionLabel: String?) {
        viewModelScope.launch {
            try {
                if (editing == null) {
                    val date = mutableDay.value
                    val moment = if (date == LocalDate.now()) System.currentTimeMillis()
                    else date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    repository.log(food.id, type, grams, portionLabel, moment)
                } else {
                    repository.correct(editing.id, food.id, type, grams, portionLabel, editing.loggedAt)
                }
                mutableMessage.value = "Guardado en este teléfono."
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                mutableMessage.value = error.message ?: "Datos no válidos."
            } catch (_: Exception) {
                mutableMessage.value = "No se pudo guardar. Inténtalo de nuevo."
            }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            try {
                repository.delete(id)
                mutableMessage.value = "Comida eliminada."
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableMessage.value = "No se pudo eliminar. Inténtalo de nuevo."
            }
        }
    }
}

private fun MealEntryEntity.asNutrients() = Nutrients(kcal, proteinG, fatG, carbsG, fiberG, sugarsG, sodiumMg)

private fun gramsText(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else decimal(value)

private fun dayTitle(day: LocalDate): String =
    if (day == LocalDate.now()) "Hoy" else DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es")).format(day)

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun NutritionScreen(viewModel: NutritionViewModel = viewModel()) {
    val day by viewModel.day.collectAsStateWithLifecycle()
    val meals by viewModel.meals.collectAsStateWithLifecycle()
    val foods by viewModel.foods.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    val total = remember(meals) { NutritionCalculator.total(meals.map { it.asNutrients() }) }
    val editing = meals.firstOrNull { it.id == editingId }
    val deleting = meals.firstOrNull { it.id == deletingId }

    Page("Comidas y bebidas", dayTitle(day)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ viewModel.shiftDay(-1) }) { Text("Día anterior") }
            OutlinedButton({ viewModel.shiftDay(1) }, enabled = day.isBefore(LocalDate.now())) { Text("Día siguiente") }
        }
        message?.let { text ->
            Notice(text)
            TextButton({ viewModel.dismissMessage() }) { Text("Cerrar aviso") }
        }
        SurfaceCard {
            Text("Total del día", style = MaterialTheme.typography.titleLarge)
            Text("${decimal(total.kcal)} kcal", style = MaterialTheme.typography.headlineMedium)
            MetricGrid(listOf(
                "${decimal(total.protein)} g" to "Proteínas",
                "${decimal(total.fat)} g" to "Grasas",
                "${decimal(total.carbs)} g" to "Carbohidratos",
            ))
            if (total.entries > 0) {
                Text("Fibra ${decimal(total.fiber)} g · Azúcares ${decimal(total.sugars)} g · Sodio ${decimal(total.sodiumMg)} mg" +
                    if (total.optionalIncomplete) " (mínimos: algunos alimentos no publican estos datos)" else "",
                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            }
        }
        Button({ adding = true }, Modifier.fillMaxWidth(), enabled = foods.isNotEmpty()) { Text("Añadir comida o bebida") }
        if (meals.isEmpty()) Text("No hay registros este día. Todo se guarda solo en este teléfono.", color = PaceColors.Muted)
        MealType.entries.forEach { type ->
            val group = meals.filter { MealType.parse(it.mealType) == type }
            if (group.isNotEmpty()) {
                SectionTitle(type.label)
                group.forEach { entry ->
                    SurfaceCard {
                        Text(entry.foodName, fontWeight = FontWeight.Bold)
                        Text("${gramsText(entry.grams)} g" + (entry.portionLabel?.let { " ($it)" } ?: "") +
                            " · ${decimal(entry.kcal)} kcal")
                        Text("Proteínas ${decimal(entry.proteinG)} g · Grasas ${decimal(entry.fatG)} g · Carbohidratos ${decimal(entry.carbsG)} g",
                            style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({ editingId = entry.id }) { Text("Corregir") }
                            OutlinedButton({ deletingId = entry.id }) { Text("Eliminar") }
                        }
                    }
                }
            }
        }
        Notice("Los valores se calculan con la cantidad que confirmas y datos de ${FoodCatalogData.SOURCE_NAME} " +
            "(${FoodCatalogData.SOURCE_RELEASE}). Son valores de referencia de tablas, no medidas de tu plato, " +
            "y no sustituyen la etiqueta del producto ni el consejo de un profesional de la salud.")
    }

    if (adding) MealEditor(foods, null, { food, type, grams, label ->
        viewModel.save(null, food, type, grams, label); adding = false
    }) { adding = false }
    if (editing != null) MealEditor(foods, editing, { food, type, grams, label ->
        viewModel.save(editing, food, type, grams, label); editingId = null
    }) { editingId = null }
    if (deleting != null) ConfirmDialog("¿Eliminar esta comida?",
        "Se borrará ${deleting.foodName} (${gramsText(deleting.grams)} g) de este teléfono. No se puede deshacer.",
        { deletingId = null }) { viewModel.delete(deleting.id); deletingId = null }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun MealEditor(
    foods: List<FoodWithPortions>,
    editing: MealEntryEntity?,
    onSave: (FoodItemEntity, MealType, Double, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf(editing?.foodId) }
    var type by rememberSaveable { mutableStateOf(editing?.mealType ?: MealType.LUNCH.name) }
    var amount by rememberSaveable { mutableStateOf(editing?.grams?.let(::gramsText) ?: "") }
    var portion by rememberSaveable { mutableStateOf(editing?.portionLabel) }
    val selected = foods.firstOrNull { it.food.id == selectedId }
    val results = remember(foods, query) {
        FoodSearch.search(foods, query, { it.food.nameEs }, { it.food.nameEn + " " + it.food.category }).take(8)
    }
    val grams = NutritionCalculator.parseGrams(amount)
    val preview = if (selected != null && grams != null) NutritionCalculator.scale(selected.food.per100(), grams) else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "Añadir comida o bebida" else "Corregir comida") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(query, { query = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Buscar alimento o bebida") })
                if (results.isEmpty()) Text("No hay coincidencias en el catálogo local.", color = PaceColors.Muted)
                results.forEach { result ->
                    val food = result.food
                    FilterChip(food.id == selectedId, { selectedId = food.id; portion = null },
                        { Text(food.nameEs + if (food.isDrink) " · bebida" else "") }, Modifier.fillMaxWidth())
                }
                if (selected != null) {
                    Text("Porciones documentadas (USDA):", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        selected.portions.sortedBy { it.grams }.forEach { option ->
                            FilterChip(portion == option.label, { portion = option.label; amount = gramsText(option.grams) },
                                { Text("${option.label} · ${gramsText(option.grams)} g") })
                        }
                    }
                }
                OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(7); portion = null },
                    Modifier.fillMaxWidth(), singleLine = true, label = { Text("Cantidad confirmada (gramos)") },
                    isError = amount.isNotBlank() && grams == null,
                    supportingText = { if (amount.isNotBlank() && grams == null) Text("Entre 0,1 y 5000 g") })
                Choices(MealType.entries, MealType.parse(type), { it.label }, { type = it.name })
                if (selected == null) Text("1) Toca un alimento de la lista.", style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                else if (grams == null) Text("2) Elige una porción o escribe los gramos para poder guardar.", style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                if (preview != null && selected != null) {
                    Text("Calculado a partir de ${gramsText(grams!!)} g: ${decimal(preview.kcal)} kcal · " +
                        "proteínas ${decimal(preview.protein)} g · grasas ${decimal(preview.fat)} g · " +
                        "carbohidratos ${decimal(preview.carbs)} g (USDA FDC ${selected.food.fdcId})",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selected != null && grams != null, onClick = {
                onSave(selected!!.food, MealType.parse(type), grams!!, portion)
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
