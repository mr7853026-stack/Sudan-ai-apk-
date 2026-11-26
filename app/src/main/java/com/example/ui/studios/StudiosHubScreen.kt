package com.example.ui.studios

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalSudanStrings
import com.example.core.model.AppLanguage
import com.example.core.model.ServiceIntegration
import com.example.core.model.StudioCreation
import com.example.core.model.UiState
import com.example.ui.components.FormattedAiContent
import com.example.ui.components.MediaHelper
import com.example.ui.components.NeonShimmerBox
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.SudanGold
import com.example.ui.viewmodel.CreativeStudiosViewModel
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun StudiosHubScreen(
    viewModel: CreativeStudiosViewModel,
    integrations: List<ServiceIntegration>,
    currentLanguage: AppLanguage,
    modifier: Modifier = Modifier
) {
    val strings = LocalSudanStrings.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val codeState by viewModel.codeState.collectAsStateWithLifecycle()
    val videoState by viewModel.videoState.collectAsStateWithLifecycle()
    val musicState by viewModel.musicState.collectAsStateWithLifecycle()
    val videoRefBitmap by viewModel.videoReferenceBitmap.collectAsStateWithLifecycle()
    val creationsHistory by viewModel.creationsHistory.collectAsStateWithLifecycle()

    val videoServiceConnected = integrations.firstOrNull { it.serviceKey == "video_api" }?.connected == true
    val musicServiceConnected = integrations.firstOrNull { it.serviceKey == "music_api" }?.connected == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = strings.studiosTitle,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
                SecondaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(strings.tabCodeStudio) },
                        icon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(strings.tabVideoStudio) },
                        icon = { Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text(strings.tabMusicStudio) },
                        icon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> CodeStudioTab(
                codeState = codeState,
                currentLanguage = currentLanguage,
                onRun = { action, stack, input, adv ->
                    viewModel.runCodeAssistant(action, stack, input, adv, currentLanguage.code)
                }
            )
            1 -> VideoStudioTab(
                videoState = videoState,
                videoServiceConnected = videoServiceConnected,
                referenceBitmap = videoRefBitmap,
                history = creationsHistory.filter { it.studioType == "video" },
                onPickBitmap = { viewModel.setVideoReferenceBitmap(it) },
                onGenerateStoryboard = { prompt, mode ->
                    viewModel.generateVideoStoryboard(prompt, mode, currentLanguage.code)
                }
            )
            2 -> MusicStudioTab(
                musicState = musicState,
                musicServiceConnected = musicServiceConnected,
                history = creationsHistory.filter { it.studioType == "music" },
                currentLanguage = currentLanguage,
                onGenerateLyrics = { prompt, style ->
                    viewModel.generateMusicLyricsAndPrompt(prompt, style, currentLanguage.code)
                }
            )
        }
    }
}

@Composable
private fun CodeStudioTab(
    codeState: UiState<String>,
    currentLanguage: AppLanguage,
    onRun: (String, String, String, Boolean) -> Unit
) {
    val strings = LocalSudanStrings.current
    val actions = listOf(
        "Generate Code" to strings.codeActionGenerate,
        "Explain Code" to strings.codeActionExplain,
        "Debug Error" to strings.codeActionDebug,
        "Build App / Website Architecture" to strings.codeActionBuildApp
    )
    val stacks = listOf("Kotlin / Compose", "TypeScript / React", "Python / FastAPI", "HTML / CSS / PWA", "SQL", "Dart / Flutter")

    var selectedAction by rememberSaveable { mutableStateOf(actions.first().first) }
    var selectedStack by rememberSaveable { mutableStateOf(stacks.first()) }
    var inputCode by rememberSaveable { mutableStateOf("") }
    var useAdvanced by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = strings.codeStudioSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            actions.forEach { (key, label) ->
                FilterChip(
                    selected = selectedAction == key,
                    onClick = { selectedAction = key },
                    label = { Text(label) }
                )
            }
        }

        Text(
            text = strings.codeLanguageLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            stacks.forEach { stack ->
                FilterChip(
                    selected = selectedStack == stack,
                    onClick = { selectedStack = stack },
                    label = { Text(stack) }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.useAdvancedModel,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = useAdvanced,
                    onCheckedChange = { useAdvanced = it }
                )
            }
        }

        OutlinedTextField(
            value = inputCode,
            onValueChange = { inputCode = it },
            placeholder = { Text(strings.codeInputPlaceholder) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("code_studio_input"),
            minLines = 4,
            maxLines = 8,
            shape = RoundedCornerShape(16.dp)
        )

        Button(
            onClick = { onRun(selectedAction, selectedStack, inputCode, useAdvanced) },
            enabled = inputCode.isNotBlank() && codeState !is UiState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("run_code_studio_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.Code, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.runCodeAssistant, fontWeight = FontWeight.Bold)
        }

        when (codeState) {
            is UiState.Loading -> NeonShimmerBox(label = strings.streamingLabel)
            is UiState.Success -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    FormattedAiContent(
                        text = codeState.data,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is UiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = codeState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            is UiState.Idle -> {}
        }
    }
}

@Composable
private fun VideoStudioTab(
    videoState: UiState<String>,
    videoServiceConnected: Boolean,
    referenceBitmap: android.graphics.Bitmap?,
    history: List<StudioCreation>,
    onPickBitmap: (android.graphics.Bitmap?) -> Unit,
    onGenerateStoryboard: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalSudanStrings.current

    var mode by rememberSaveable { mutableStateOf("Text-to-Video") }
    var prompt by rememberSaveable { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onPickBitmap(MediaHelper.loadScaledBitmapFromUri(context, uri))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(strings.videoStudioTitle, style = MaterialTheme.typography.headlineSmall)

        // Honest External API Integration Notice
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, SudanGold)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = SudanGold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (videoServiceConnected) "External Video API Enabled" else strings.videoApiStatusBannerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = SudanGold
                    )
                    Text(
                        text = strings.videoApiStatusBannerBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == "Text-to-Video",
                onClick = { mode = "Text-to-Video" },
                label = { Text(strings.videoModeTextToVideo) }
            )
            FilterChip(
                selected = mode == "Image-to-Video",
                onClick = { mode = "Image-to-Video" },
                label = { Text(strings.videoModeImageToVideo) }
            )
        }

        if (mode == "Image-to-Video") {
            if (referenceBitmap != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = referenceBitmap.asImageBitmap(),
                        contentDescription = "Start Frame",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                    IconButton(onClick = { onPickBitmap(null) }) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.clearReferenceImage)
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.uploadReferenceImage)
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            placeholder = { Text(strings.videoPromptPlaceholder) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(16.dp)
        )

        Button(
            onClick = { onGenerateStoryboard(prompt, mode) },
            enabled = prompt.isNotBlank() && videoState !is UiState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.Movie, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.generateStoryboardBtn, fontWeight = FontWeight.Bold)
        }

        // Disabled external video render button clearly marked unavailable until API connected
        OutlinedButton(
            onClick = {},
            enabled = false,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(strings.renderVideoBtnDisabled)
        }

        when (videoState) {
            is UiState.Loading -> NeonShimmerBox(label = strings.streamingLabel)
            is UiState.Success -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    FormattedAiContent(text = videoState.data, modifier = Modifier.padding(16.dp))
                }
            }
            is UiState.Error -> {
                Text(videoState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Idle -> {}
        }

        if (history.isNotEmpty()) {
            Text(strings.videoHistoryTitle, style = MaterialTheme.typography.titleMedium)
            history.take(5).forEach { item ->
                CreationHistoryCard(item = item)
            }
        }
    }
}

@Composable
private fun MusicStudioTab(
    musicState: UiState<String>,
    musicServiceConnected: Boolean,
    history: List<StudioCreation>,
    currentLanguage: AppLanguage,
    onGenerateLyrics: (String, String) -> Unit
) {
    val strings = LocalSudanStrings.current
    val styles = remember(currentLanguage) {
        if (currentLanguage == AppLanguage.AR) {
            listOf(
                "Sudanese Tarab & Oud",
                "Khartoum Afro-Beats",
                "Arabic Pop Modern",
                "Lo-Fi Chill",
                "Cinematic Orchestral",
                "Hip-Hop / Rap"
            )
        } else {
            listOf(
                "Sudanese Tarab & Oud",
                "Khartoum Afro-Beats",
                "Modern Arabic Pop",
                "Lo-Fi Chill",
                "Cinematic Orchestral",
                "Hip-Hop / Rap"
            )
        }
    }

    var selectedStyle by rememberSaveable { mutableStateOf(styles.first()) }
    var prompt by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(strings.musicStudioTitle, style = MaterialTheme.typography.headlineSmall)

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, SudanGold)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = SudanGold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (musicServiceConnected) "External Music API Connected" else strings.musicApiStatusBannerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = SudanGold
                    )
                    Text(
                        text = strings.musicApiStatusBannerBody,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        Text(strings.musicStyleLabel, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            styles.forEach { style ->
                FilterChip(
                    selected = selectedStyle == style,
                    onClick = { selectedStyle = style },
                    label = { Text(style) }
                )
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            placeholder = { Text(strings.musicPromptPlaceholder) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(16.dp)
        )

        Button(
            onClick = { onGenerateLyrics(prompt, selectedStyle) },
            enabled = prompt.isNotBlank() && musicState !is UiState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.generateLyricsPromptBtn, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = {},
            enabled = false,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(strings.synthesizeAudioBtnDisabled)
        }

        when (musicState) {
            is UiState.Loading -> NeonShimmerBox(label = strings.streamingLabel)
            is UiState.Success -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    FormattedAiContent(text = musicState.data, modifier = Modifier.padding(16.dp))
                }
            }
            is UiState.Error -> {
                Text(musicState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Idle -> {}
        }

        if (history.isNotEmpty()) {
            Text(strings.musicHistoryTitle, style = MaterialTheme.typography.titleMedium)
            history.take(5).forEach { item ->
                CreationHistoryCard(item = item)
            }
        }
    }
}

@Composable
private fun CreationHistoryCard(item: StudioCreation) {
    val context = LocalContext.current
    val strings = LocalSudanStrings.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        copyToClipboard(context, item.title, item.outputText, strings.copiedToast)
                    }
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copyCode, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.copyCode)
                }
            }
            Text(
                text = item.style,
                style = MaterialTheme.typography.labelSmall,
                color = SudanGold
            )
            Text(
                text = item.outputText.take(240) + if (item.outputText.length > 240) "..." else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
