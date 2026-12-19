package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.PhotoUtils
import com.example.localization.AppLanguage
import com.example.localization.LocalHabeshaStrings
import com.example.models.HabeshaCatalog
import com.example.models.UserProfile
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.ProfilePhotoView
import com.example.ui.components.TibebDivider
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateProfileScreen(
    existingProfile: UserProfile?,
    defaultDisplayName: String,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    isSaving: Boolean,
    isGeneratingBio: Boolean,
    onGenerateBio: (
        name: String,
        city: String,
        interests: List<String>,
        existingBio: String,
        onPartialBio: (String) -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onSave: (
        name: String,
        age: Int,
        gender: String,
        lookingFor: String,
        city: String,
        bio: String,
        photos: List<String>,
        interests: List<String>,
        onError: (String) -> Unit
    ) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    if (onCancel != null) {
        BackHandler(onBack = onCancel)
    }

    val strings = LocalHabeshaStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember(existingProfile) { mutableStateOf(existingProfile?.name ?: defaultDisplayName) }
    var ageText by remember(existingProfile) {
        mutableStateOf(if (existingProfile != null) existingProfile.ageInt.toString() else "24")
    }
    var gender by remember(existingProfile) { mutableStateOf(existingProfile?.gender ?: "female") }
    var lookingFor by remember(existingProfile) { mutableStateOf(existingProfile?.lookingFor ?: "everyone") }
    var city by remember(existingProfile) { mutableStateOf(existingProfile?.city ?: HabeshaCatalog.cities.first()) }
    var bio by remember(existingProfile) { mutableStateOf(existingProfile?.bio ?: "") }
    val photos = remember(existingProfile) {
        mutableStateListOf<String>().apply { addAll(existingProfile?.photos ?: emptyList()) }
    }
    val selectedInterests = remember(existingProfile) {
        mutableStateListOf<String>().apply { addAll(existingProfile?.interests ?: listOf("Buna & Coffee", "Music & Eskista")) }
    }
    var cityMenuOpen by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && photos.size < 4) {
            isProcessingPhoto = true
            errorMsg = null
            scope.launch {
                val res = PhotoUtils.encodePickedPhoto(context, uri)
                isProcessingPhoto = false
                res.onSuccess { encoded ->
                    photos.add(encoded)
                }.onFailure { err ->
                    errorMsg = err.localizedMessage ?: "Could not add photo"
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onCancel != null) {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("edit_profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.back
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (existingProfile == null) strings.createProfileTitle else strings.editProfileTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            LanguageTogglePill(
                currentLanguage = currentLanguage,
                onSelectLanguage = onSelectLanguage,
                modifier = Modifier.padding(end = 8.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (existingProfile == null) {
                    Text(
                        text = strings.createProfileSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TibebDivider()

                // Photos Section (Zero-Permission Android Photo Picker)
                Text(
                    text = "${strings.photosLabel} (${photos.size}/4)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(photos) { index, photo ->
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            ProfilePhotoView(
                                photoRef = photo,
                                name = name.ifBlank { "H" },
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                            ) {
                                IconButton(
                                    onClick = { photos.removeAt(index) },
                                    modifier = Modifier.testTag("remove_photo_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = strings.removePhoto,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (photos.size < 4) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .size(96.dp)
                                    .border(
                                        width = 1.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .clickable(enabled = !isProcessingPhoto) {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("add_photo_button")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (isProcessingPhoto) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AddAPhoto,
                                            contentDescription = strings.addPhoto,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = strings.addPhoto,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Name & Age
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 60) name = it },
                        label = { Text(strings.nameLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_name_input")
                    )
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { input ->
                            val digits = input.filter { it.isDigit() }.take(2)
                            ageText = digits
                        },
                        label = { Text(strings.ageLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(116.dp)
                            .testTag("profile_age_input")
                    )
                }

                // Gender chips
                Text(
                    text = strings.genderLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "female" to strings.female,
                        "male" to strings.male,
                        "other" to strings.other
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = gender == code,
                            onClick = { gender = code },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("gender_chip_$code")
                        )
                    }
                }

                // Looking for chips
                Text(
                    text = strings.lookingForLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "everyone" to strings.everyone,
                        "female" to strings.female,
                        "male" to strings.male
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = lookingFor == code,
                            onClick = { lookingFor = code },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.testTag("looking_for_chip_$code")
                        )
                    }
                }

                // City dropdown
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedCard(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { cityMenuOpen = true }
                            .testTag("city_selector")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = strings.cityLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = city,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = strings.cityLabel
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = cityMenuOpen,
                        onDismissRequest = { cityMenuOpen = false }
                    ) {
                        HabeshaCatalog.cities.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    city = option
                                    cityMenuOpen = false
                                }
                            )
                        }
                    }
                }

                // Bio with AI Writer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.bioLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = {
                            errorMsg = null
                            onGenerateBio(
                                name,
                                city,
                                selectedInterests.toList(),
                                bio,
                                { partial -> bio = partial },
                                { err -> errorMsg = err }
                            )
                        },
                        enabled = !isGeneratingBio && !isSaving,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_write_bio_button")
                    ) {
                        if (isGeneratingBio) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.aiWritingBio)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.aiWriteBio)
                        }
                    }
                }
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 300) bio = it },
                    placeholder = { Text(strings.bioHint) },
                    minLines = 3,
                    maxLines = 5,
                    supportingText = { Text("${bio.length}/300") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_bio_input")
                )

                // Interests
                Text(
                    text = "${strings.interestsLabel} (${selectedInterests.size}/8)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HabeshaCatalog.interests.forEach { interest ->
                        val active = interest in selectedInterests
                        FilterChip(
                            selected = active,
                            onClick = {
                                if (active) selectedInterests.remove(interest)
                                else if (selectedInterests.size < 8) selectedInterests.add(interest)
                            },
                            label = { Text(interest, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = {
                        val parsedAge = ageText.toIntOrNull() ?: 0
                        if (name.trim().length < 2 || parsedAge !in 18..99 || city.isBlank()) {
                            errorMsg = strings.profileValidationError
                        } else {
                            errorMsg = null
                            onSave(
                                name.trim(),
                                parsedAge,
                                gender,
                                lookingFor,
                                city,
                                bio.trim(),
                                photos.toList(),
                                selectedInterests.toList()
                            ) { err -> errorMsg = err }
                        }
                    },
                    enabled = !isSaving && !isProcessingPhoto,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_profile_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(strings.creatingProfile)
                    } else {
                        Text(
                            text = strings.saveProfile,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
