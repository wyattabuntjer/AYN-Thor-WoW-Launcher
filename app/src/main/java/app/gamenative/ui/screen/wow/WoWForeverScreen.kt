package app.gamenative.ui.screen.wow

import app.gamenative.externaldisplay.PadSettings
import android.content.Context
import android.os.Build
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import app.gamenative.ui.theme.WowCream
import app.gamenative.ui.theme.WowCrimsonBottom
import app.gamenative.ui.theme.WowCrimsonTop
import app.gamenative.ui.theme.WowFrame
import app.gamenative.ui.theme.WowFrameInner
import app.gamenative.ui.theme.WowStoneBottom
import app.gamenative.ui.theme.WowStoneTop
import app.gamenative.ui.theme.WowTitle
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.gamenative.BuildConfig
import app.gamenative.PluviaApp
import app.gamenative.events.AndroidEvent
import app.gamenative.ui.screen.wow.WowClientDownloader.BUILD_INFO
import app.gamenative.ui.screen.wow.WowClientDownloader.FLAVOR_DIR
import app.gamenative.ui.screen.wow.WowClientDownloader.TARGET_PRODUCT
import app.gamenative.ui.theme.WowBackgroundGradient
import app.gamenative.ui.theme.WowBronze
import app.gamenative.ui.theme.WowError
import app.gamenative.ui.theme.WowGold
import androidx.compose.material.icons.filled.Speed
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import app.gamenative.ui.theme.wowPanelFrame
import app.gamenative.ui.theme.wowSlot
import app.gamenative.ui.theme.wowBevel
import app.gamenative.ui.theme.WowFaceBottom
import app.gamenative.ui.theme.WowFaceTop
import app.gamenative.ui.theme.WowRule
import app.gamenative.ui.theme.WowBevelButton
import app.gamenative.utils.LsfgVkManager
import app.gamenative.ui.theme.WowMuted
import app.gamenative.ui.theme.WowSubtle
import app.gamenative.utils.AppUpdater
import app.gamenative.utils.StorageUtils
import app.gamenative.utils.renderReleaseNotes
import com.winlator.container.Container
import com.winlator.container.ContainerManager
import com.winlator.contents.ContentProfile
import com.winlator.contents.ContentsManager
import com.winlator.core.FileUtils
import com.winlator.core.GPUInformation
import com.winlator.core.TarCompressorUtils
import com.winlator.xenvironment.ImageFs
import com.winlator.xenvironment.ImageFsInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import timber.log.Timber
import java.io.File

object WoWLauncherState {
    var shouldAutoLaunch = false
}

private const val CONTAINER_ID = "wow_forever"
private const val READY_STATUS = "Ready to launch"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WoWForeverScreen(
    onLaunch: (appId: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gpu = remember { GpuProfile.detect(context) }

    var flavor by remember { mutableStateOf(WowFlavor.load(context)) }
    var buttonPad by remember { mutableStateOf(ButtonPad.isEnabled(context, flavor)) }
    var r3Toggle by remember { mutableStateOf(ButtonPad.r3Toggle(context, flavor)) }
    var region by remember { mutableStateOf(WowFlavor.region) }
    var forceGamepadUi by remember { mutableStateOf(ButtonPad.forceGamepadUi(context, flavor)) }
    var gamePath by remember { mutableStateOf(GamePath.load(context)) }
    var files by remember { mutableStateOf(GamePath.Status()) }
    var isLaunching by remember { mutableStateOf(false) }
    var launchJob by remember { mutableStateOf<Job?>(null) }
    var hasSavedLogin by remember { mutableStateOf(BattleNetSignIn.load(context) != null) }
    var autoLogin by remember { mutableStateOf(BattleNetSignIn.autoLoginEnabled(context)) }
    // Ready to play: either a login is saved, or auto-login is off and you sign in by hand.
    val loginReady = hasSavedLogin || !autoLogin
    var showLoginDialog by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf(READY_STATUS) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showStoragePermissionDialog by remember { mutableStateOf(false) }
    var versionStatus by remember { mutableStateOf<WowClientDownloader.VersionCheckResult?>(null) }
    var isCheckingVersion by remember { mutableStateOf(false) }
    var isUpdating by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("") }
    var appUpdate by remember { mutableStateOf<AppUpdater.Release?>(null) }
    var betaUpdates by remember { mutableStateOf(AppUpdater.betaEnabled(context)) }
    var skipAutoUpdates by remember { mutableStateOf(AppUpdater.skipAutoUpdates(context)) }
    var isDownloadingAppUpdate by remember { mutableStateOf(false) }
    var appUpdateProgress by remember { mutableFloatStateOf(0f) }
    var showAppUpdateDialog by remember { mutableStateOf(false) }
    var showLsfgDialog by remember { mutableStateOf(false) }
    var lsfgHasDll by remember { mutableStateOf(LsfgVkManager.isDllAvailable()) }
    var lsfgOn by remember { mutableStateOf(LsfgVkManager.userEnabled(context)) }
    var lsfgMessage by remember { mutableStateOf<String?>(null) }
    var showAppUpdatePermissionDialog by remember { mutableStateOf(false) }
    var pendingInstallPermission by remember { mutableStateOf(false) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }

    suspend fun fetchAppUpdate(manual: Boolean = false): AppUpdater.Release? {
        // With "skip automatic app updates" on, only a manual refresh looks for a new app version.
        if (skipAutoUpdates && !manual) return null
        val release = AppUpdater.check(includeBeta = betaUpdates)
        appUpdate = release
        if (release != null) {
            showAppUpdateDialog = true
        }
        return release
    }

    fun checkAppUpdate(manual: Boolean = false) {
        scope.launch { fetchAppUpdate(manual) }
    }

    fun installOrRequestPermission(apk: File) {
        if (AppUpdater.canInstall(context)) {
            AppUpdater.install(context, apk)
        } else {
            pendingInstallPermission = true
            showAppUpdatePermissionDialog = true
        }
    }

    fun performAppUpdate() {
        val target = appUpdate ?: return
        if (isDownloadingAppUpdate) return
        downloadedApk?.takeIf { it.exists() && it.length() == target.sizeBytes }?.let { apk ->
            installOrRequestPermission(apk)
            return
        }
        isDownloadingAppUpdate = true
        appUpdateProgress = 0f
        errorMessage = null
        scope.launch {
            try {
                val apk = AppUpdater.download(context, target) { progress ->
                    appUpdateProgress = progress
                }
                downloadedApk = apk
                isDownloadingAppUpdate = false
                installOrRequestPermission(apk)
            } catch (e: Exception) {
                Timber.e(e, "Error downloading app update")
                errorMessage = "App update download failed: ${e.message}"
                isDownloadingAppUpdate = false
            }
        }
    }

    suspend fun fetchVersionStatus() {
        isCheckingVersion = true
        versionStatus = withContext(Dispatchers.IO) { WowClientDownloader.checkVersion(File(gamePath)) }
        isCheckingVersion = false
    }

    fun checkVersionStatus() {
        if (!File(gamePath, BUILD_INFO).exists()) return
        scope.launch { fetchVersionStatus() }
    }

    fun checkFiles(): Boolean {
        files = GamePath.status(context, gamePath)
        if (files.isWrongGame) {
            errorMessage = "Incompatible game (${files.product}). ${flavor.label} needs a $BUILD_INFO entry for $TARGET_PRODUCT."
        }
        return files.isReady
    }

    fun selectFlavor(selected: WowFlavor) {
        if (selected == flavor || isLaunching || isUpdating) return
        WowFlavor.select(context, selected)
        flavor = selected
        buttonPad = ButtonPad.isEnabled(context, selected)
        forceGamepadUi = ButtonPad.forceGamepadUi(context, selected)
        r3Toggle = ButtonPad.r3Toggle(context, selected)
        errorMessage = null
        versionStatus = null
        gamePath = GamePath.load(context)
        if (checkFiles()) checkVersionStatus()
    }

    fun denyStorageAccess() {
        files = files.copy(hasStorageAccess = false)
        showStoragePermissionDialog = true
    }

    fun resetLaunch() {
        launchJob?.cancel()
        launchJob = null
        isLaunching = false
        statusText = READY_STATUS
    }

    fun launchGame() {
        if (isLaunching || files.isWrongGame) return
        if (!loginReady) {
            showLoginDialog = true
            return
        }
        if (!files.hasStorageAccess) {
            showStoragePermissionDialog = true
            return
        }
        isLaunching = true
        errorMessage = null
        statusText = "Preparing components..."

        launchJob = scope.launch {
            try {
                val containerId = withContext(Dispatchers.IO) {
                    prepareLaunch(context, File(gamePath), gpu) { msg ->
                        scope.launch(Dispatchers.Main) { statusText = msg }
                    }
                }
                statusText = "Booting into ${flavor.gameName}..."
                onLaunch(containerId)
                // login.txt holds the password in plain text: remove it after the game starts (5 min on a build's first launch, 1 min after).
                if (BattleNetSignIn.autoLoginEnabled(context)) BattleNetSignIn.scheduleLoginFileRemoval(context, File(gamePath))
            } catch (e: CancellationException) {
                throw e
            } catch (_: StorageAccessDeniedException) {
                isLaunching = false
                statusText = READY_STATUS
                denyStorageAccess()
            } catch (e: Exception) {
                Timber.e(e, "Error launching WoW Forever")
                errorMessage = e.message ?: "Launch failed"
                statusText = "Launch failed"
                isLaunching = false
            }
        }
    }

    LifecycleResumeEffect(gamePath) {
        checkFiles()
        isLaunching = false
        statusText = READY_STATUS
        if (versionStatus == null && !WoWLauncherState.shouldAutoLaunch) {
            checkVersionStatus()
        }
        if (appUpdate == null && !WoWLauncherState.shouldAutoLaunch) {
            checkAppUpdate()
        }
        if (pendingInstallPermission && AppUpdater.canInstall(context)) {
            pendingInstallPermission = false
            downloadedApk?.takeIf { it.exists() }?.let { AppUpdater.install(context, it) }
        }
        onPauseOrDispose {
            launchJob?.cancel()
            launchJob = null
        }
    }

    DisposableEffect(Unit) {
        val reset: (Any) -> Unit = { resetLaunch() }
        PluviaApp.events.on<AndroidEvent.ForceCloseApp, Unit>(reset)
        PluviaApp.events.on<AndroidEvent.GuestProgramTerminated, Unit>(reset)
        onDispose {
            PluviaApp.events.off<AndroidEvent.ForceCloseApp, Unit>(reset)
            PluviaApp.events.off<AndroidEvent.GuestProgramTerminated, Unit>(reset)
        }
    }

    val lsfgDllPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val problem = LsfgVkManager.importDll(context, uri)
        lsfgMessage = problem
        lsfgHasDll = LsfgVkManager.isDllAvailable()
        if (problem == null) {
            lsfgOn = true
            LsfgVkManager.setUserEnabled(context, true)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val path = StorageUtils.getPathFromTreeUri(context, uri) ?: return@rememberLauncherForActivityResult
        val root = GamePath.findGameRoot(File(path))
        if (root == null) {
            errorMessage = "No $BUILD_INFO found in $path. Pick the folder that contains $BUILD_INFO and Data/."
            return@rememberLauncherForActivityResult
        }
        errorMessage = null
        gamePath = root.absolutePath
        GamePath.save(context, gamePath)
        versionStatus = null
        val ok = checkFiles()
        if (!files.hasStorageAccess) {
            showStoragePermissionDialog = true
        } else if (ok) {
            checkVersionStatus()
        }
    }

    val filesMissing = !(files.dataExists && files.buildInfoExists)
    val canUpdate = !isLaunching && !isUpdating && !filesMissing && !files.isWrongGame
    // The game won't start until auto-login is set up or switched off.
    val canPlay = canUpdate && loginReady && files.hasStorageAccess
    val busy = isLaunching || isUpdating

    fun performUpdate() {
        val target = versionStatus ?: return
        if (isUpdating || isLaunching) return
        if (!files.hasStorageAccess) {
            showStoragePermissionDialog = true
            return
        }
        isUpdating = true
        updateStatusText = "Connecting to Blizzard CDN..."
        errorMessage = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    WowClientDownloader.updateGame(File(gamePath), target) { msg ->
                        scope.launch(Dispatchers.Main) { updateStatusText = msg }
                    }
                }
                checkFiles()
                versionStatus = versionStatus?.copy(isOutdated = false, localVersion = target.remoteVersion)
                isUpdating = false
                // Stay on the launcher after an update: the Play button is ready when you are.
                updateStatusText = ""
            } catch (e: Exception) {
                Timber.e(e, "Error updating game")
                if (e.isPermissionDenied()) denyStorageAccess()
                errorMessage = "Update failed: ${e.message}"
                isUpdating = false
            }
        }
    }

    LaunchedEffect(gamePath) {
        // A previous run may have been killed before the login file was removed.
        withContext(Dispatchers.IO) { BattleNetSignIn.removeLoginFile(File(gamePath)) }
        val ready = checkFiles()
        if (!files.hasStorageAccess && (files.dataExists || files.buildInfoExists)) {
            showStoragePermissionDialog = true
        }
        Timber.i("WoWForeverScreen LaunchedEffect: gamePath=$gamePath, ready=$ready, hasSavedLogin=$hasSavedLogin, shouldAutoLaunch=${WoWLauncherState.shouldAutoLaunch}")
        when {
            !ready || !loginReady -> {
                WoWLauncherState.shouldAutoLaunch = false
                PluviaApp.events.emit(AndroidEvent.ClearBootingSplash)
                if (ready) {
                    checkVersionStatus()
                    checkAppUpdate()
                }
            }
            !WoWLauncherState.shouldAutoLaunch -> {
                checkVersionStatus()
                checkAppUpdate()
            }
            else -> {
                val updateJob = async { fetchAppUpdate() }
                fetchVersionStatus()
                val update = updateJob.await()
                Timber.i("WoWForeverScreen LaunchedEffect: isOutdated=${versionStatus?.isOutdated}, appUpdate=$update")
                WoWLauncherState.shouldAutoLaunch = false
                if (versionStatus?.isOutdated == true || update != null) {
                    PluviaApp.events.emit(AndroidEvent.ClearBootingSplash)
                } else {
                    launchGame()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(WowBackgroundGradient))
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "WORLD OF WARCRAFT",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Serif,
                    letterSpacing = 5.sp,
                    color = WowTitle,
                )
                Text(
                    text = flavor.subtitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    letterSpacing = 3.sp,
                    color = WowFrame,
                )
                Spacer(modifier = Modifier.height(8.dp))
                WowRule(modifier = Modifier.fillMaxWidth(0.6f))
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = "${gpu.edition} Edition", fontSize = 11.sp, color = WowSubtle)
                Spacer(modifier = Modifier.height(12.dp))
                FlavorSelector(selected = flavor, enabled = !isLaunching && !isUpdating, onSelect = { selectFlavor(it) })
                LaunchSwitches(
                    enabled = !isLaunching,
                    buttonPad = buttonPad,
                    onButtonPad = {
                        buttonPad = it
                        ButtonPad.setEnabled(context, flavor, it)
                    },
                    forceGamepadUi = forceGamepadUi,
                    onForceGamepadUi = {
                        forceGamepadUi = it
                        ButtonPad.setForceGamepadUi(context, flavor, it)
                    },
                    r3Toggle = r3Toggle,
                    onR3Toggle = {
                        r3Toggle = it
                        ButtonPad.setR3Toggle(context, flavor, it)
                    },
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            WowPanel {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    SectionTitle("ENVIRONMENT READINESS", WowGold)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Two columns of compact rows; a row wraps to the next line only if the screen is too narrow.
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CheckItem(
                            label = if (files.exeExists) "ARM64 Binary (${files.exeName})" else "ARM64 Binary (downloads on Play)",
                            ready = files.exeExists,
                            warning = !files.exeExists,
                        )
                        CheckItem(label = "Game Asset Archives (Data/)", ready = files.dataExists)
                        CheckItem(
                            label = if (files.isWrongGame) "Install Info ($BUILD_INFO - requires $TARGET_PRODUCT)" else "Install Info ($BUILD_INFO)",
                            ready = files.buildInfoExists && !files.isWrongGame
                        )
                        CheckItem(label = "All Files Access Permission", ready = files.hasStorageAccess)
                        CheckItem(
                            label = when {
                                !autoLogin -> "Battle.net Login (Auto-login off, sign in by hand)"
                                hasSavedLogin -> "Battle.net Login (Configured)"
                                else -> "Battle.net Login (Configure below, or turn off auto-login)"
                            },
                            ready = loginReady,
                        )
                        appUpdate?.let {
                            CheckItem(
                                label = "App Build: v${BuildConfig.VERSION_NAME} (v${it.version} available)",
                                ready = false,
                                warning = true,
                            )
                        } ?: CheckItem(
                            label = "App Build: v${BuildConfig.VERSION_NAME}",
                            ready = true,
                        )
                        versionStatus?.let { version ->
                            CheckItem(
                                label = if (version.isOutdated) {
                                    "Client Build: ${version.localVersion} (Update ${version.remoteVersion} available)"
                                } else {
                                    "Client Build: ${version.localVersion} (Up to date)"
                                },
                                ready = !version.isOutdated,
                                warning = true,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = WowFrameInner)
                    Spacer(modifier = Modifier.height(6.dp))

                    Text(text = "Target Path: $gamePath", fontSize = 10.sp, color = WowSubtle, maxLines = 1)

                    errorMessage?.let {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = "Error: $it", fontSize = 12.sp, color = WowError, fontWeight = FontWeight.Medium)
                    }
                }
            }

            versionStatus?.takeIf { it.isOutdated }?.let { version ->
                Spacer(modifier = Modifier.height(16.dp))
                WowPanel(accent = Color(0xFFB13A2A), innerTop = Color(0xFF2A130F), innerBottom = Color(0xFF170A08)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = WowError, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            SectionTitle("GAME UPDATE REQUIRED", WowError)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Live servers require build ${version.remoteVersion}, but local files are build ${version.localVersion}. Logging in may fail or disconnect at realm selection.",
                            fontSize = 12.sp,
                            color = Color(0xFFFED7D7),
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap Update below to download the latest files directly from Blizzard's CDN over Wi-Fi.",
                            fontSize = 11.sp,
                            color = WowCream
                        )
                    }
                }
            }

            appUpdate?.let { update ->
                Spacer(modifier = Modifier.height(16.dp))
                WowPanel {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = WowGold, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            SectionTitle("APP UPDATE AVAILABLE (v${update.version})", WowGold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "A new release is available on GitHub. Tap below to view notes and update.",
                            fontSize = 12.sp,
                            color = WowCream,
                            lineHeight = 16.sp,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        PrimaryButton(
                            text = when {
                                isDownloadingAppUpdate -> "DOWNLOADING UPDATE..."
                                downloadedApk?.exists() == true -> "INSTALL UPDATE (v${update.version})"
                                else -> "UPDATE APP (v${update.version})"
                            },
                            icon = Icons.Default.Refresh,
                            enabled = !isDownloadingAppUpdate && !isLaunching && !isUpdating,
                            onClick = {
                                if (downloadedApk?.exists() == true) {
                                    performAppUpdate()
                                } else {
                                    showAppUpdateDialog = true
                                }
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isLaunching || isUpdating || (isCheckingVersion && WoWLauncherState.shouldAutoLaunch)) {
                    CircularProgressIndicator(color = WowGold, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = when {
                            isUpdating -> updateStatusText
                            isLaunching -> statusText
                            else -> "Checking for game updates..."
                        },
                        fontSize = 13.sp,
                        color = WowCream,
                        textAlign = TextAlign.Center
                    )
                } else {
                    if (filesMissing) {
                        WowBevelButton(
                            onClick = { folderPicker.launch(null) },
                            modifier = Modifier.fillMaxWidth(0.85f).height(48.dp),
                            radius = 10.dp,
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp), tint = WowGold)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("LOCATE GAME FILES", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WowGold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    when {
                        versionStatus?.isOutdated == true -> {
                            PrimaryButton(
                                text = "UPDATE TO ${versionStatus?.remoteVersion}",
                                icon = Icons.Default.Refresh,
                                enabled = canUpdate,
                                onClick = ::performUpdate,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            WowBevelButton(
                                onClick = ::launchGame,
                                enabled = canPlay,
                                modifier = Modifier.fillMaxWidth(0.85f).height(48.dp),
                                radius = 10.dp,
                                faceTop = Color(0xFF3A1710),
                                faceBottom = Color(0xFF1E0C08),
                                edgeLight = Color(0xFFD25A46),
                                edgeDark = Color(0xFF6A1F14),
                            ) {
                                Text(text = "LAUNCH ANYWAY (OUTDATED)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WowError)
                            }
                        }
                        !files.hasStorageAccess -> PrimaryButton(
                            text = "GRANT STORAGE PERMISSION",
                            icon = Icons.Default.FolderOpen,
                            enabled = !isLaunching && !isUpdating,
                            onClick = { StorageUtils.requestManageExternalStoragePermission(context) },
                        )
                        !loginReady -> PrimaryButton(
                            text = "SET UP LOGIN TO PLAY",
                            icon = Icons.Default.Key,
                            enabled = canUpdate,
                            onClick = { showLoginDialog = true },
                        )
                        else -> PrimaryButton(
                            text = if (files.isWrongGame) "${flavor.label.uppercase()} INSTALL REQUIRED" else "PLAY ${flavor.shortName.uppercase()}",
                            icon = Icons.Default.PlayArrow,
                            enabled = canPlay,
                            onClick = ::launchGame,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(0.95f),
                ) {
                    LinkButton("Refresh Status", Icons.Default.Refresh, enabled = !busy) {
                        checkFiles()
                        checkVersionStatus()
                        checkAppUpdate(manual = true)
                    }
                    if (!filesMissing) {
                        LinkButton("Change Location", Icons.Default.FolderOpen, enabled = !busy) { folderPicker.launch(null) }
                    }
                    if (autoLogin) {
                        LinkButton(
                            text = if (hasSavedLogin) "Update Login" else "Configure Login",
                            icon = Icons.Default.Key,
                            enabled = !busy,
                        ) {
                            showLoginDialog = true
                        }
                        if (hasSavedLogin) {
                            LinkButton("Forget Saved Login", Icons.Default.Delete, enabled = !busy) {
                                BattleNetSignIn.forget(context)
                                BattleNetSignIn.removeLoginFile(File(gamePath))
                                hasSavedLogin = false
                            }
                        }
                        LinkButton("Turn Off Auto-Login", KeyOffIcon, enabled = !busy) {
                            BattleNetSignIn.forget(context)
                            BattleNetSignIn.removeLoginFile(File(gamePath))
                            BattleNetSignIn.setAutoLoginEnabled(context, false)
                            hasSavedLogin = false
                            autoLogin = false
                        }
                    } else {
                        LinkButton("Turn On Auto-Login", Icons.Default.Key, enabled = !busy) {
                            showLoginDialog = true
                        }
                    }
                    LinkButton(
                        text = when {
                            !lsfgHasDll -> "Frame Generation: set up"
                            lsfgOn -> "Frame Generation: On"
                            else -> "Frame Generation: Off"
                        },
                        icon = Icons.Default.Speed,
                        enabled = !isLaunching,
                    ) {
                        lsfgMessage = null
                        showLsfgDialog = true
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (betaUpdates) "Beta app updates: On (tap to turn off)" else "Beta app updates: Off (tap to turn on)",
                fontSize = 11.sp,
                color = WowSubtle,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        betaUpdates = !betaUpdates
                        AppUpdater.setBetaEnabled(context, betaUpdates)
                        appUpdate = null
                        checkAppUpdate()
                    }
                    .padding(vertical = 8.dp),
            )
            Text(
                text = if (skipAutoUpdates) "Skip automatic app updates: On (tap to turn off)" else "Skip automatic app updates: Off (tap to turn on)",
                fontSize = 11.sp,
                color = WowSubtle,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        skipAutoUpdates = !skipAutoUpdates
                        AppUpdater.setSkipAutoUpdates(context, skipAutoUpdates)
                        if (skipAutoUpdates) appUpdate = null
                    }
                    .padding(vertical = 8.dp),
            )
            Text(
                text = "Region: ${region.name} (tap to change)",
                fontSize = 11.sp,
                color = WowSubtle,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isLaunching && !isUpdating) {
                        region = region.next
                        WowFlavor.setRegion(context, region)
                        // A different region has its own servers and game build, so check again.
                        versionStatus = null
                        checkVersionStatus()
                    }
                    .padding(vertical = 8.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showLsfgDialog) {
        AlertDialog(
            onDismissRequest = { showLsfgDialog = false },
            title = { Text(text = "Frame Generation", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = WowGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (lsfgHasDll) {
                            "Lossless.dll is installed. Frame generation is ${if (lsfgOn) "on" else "off"}. When on, adjust the multiplier and flow scale from the in-game quick menu."
                        } else {
                            "Frame generation uses the Lossless Scaling engine, which this app can't include. Buy Lossless Scaling on Steam, copy Lossless.dll from its install folder to this device, then choose it here. The file stays on your device."
                        },
                        fontSize = 13.sp,
                        color = WowCream,
                        lineHeight = 18.sp,
                    )
                    lsfgMessage?.let { Text(text = it, fontSize = 12.sp, color = WowMuted, lineHeight = 16.sp) }
                    if (lsfgHasDll) {
                        TextButton(onClick = {
                            lsfgOn = !lsfgOn
                            LsfgVkManager.setUserEnabled(context, lsfgOn)
                        }) { Text(if (lsfgOn) "TURN OFF" else "TURN ON", color = WowGold, fontWeight = FontWeight.Bold) }
                        TextButton(onClick = {
                            LsfgVkManager.removeDll(context)
                            lsfgHasDll = false
                            lsfgOn = false
                            LsfgVkManager.setUserEnabled(context, false)
                            lsfgMessage = null
                        }) { Text("REMOVE Lossless.dll", color = WowMuted) }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { lsfgDllPicker.launch(arrayOf("*/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = WowBronze, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(if (lsfgHasDll) "REPLACE DLL" else "CHOOSE DLL", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLsfgDialog = false }) { Text("CLOSE", color = WowMuted) }
            },
            containerColor = WowStoneTop,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.border(3.dp, WowFrame, RoundedCornerShape(10.dp)),
        )
    }

    if (showLoginDialog) {
        BattleNetCredentialDialog(
            onDismiss = { showLoginDialog = false },
            onConfirm = { login ->
                showLoginDialog = false
                BattleNetSignIn.save(context, login)
                BattleNetSignIn.setAutoLoginEnabled(context, true)
                hasSavedLogin = true
                autoLogin = true
            },
        )
    }

    if (showStoragePermissionDialog) {
        AlertDialog(
            onDismissRequest = { showStoragePermissionDialog = false },
            title = { Text(text = "Storage Permission Required", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = WowGold) },
            text = {
                Text(
                    text = "Android requires 'All files access' for WoW Forever to read and update game files in this directory.\n\nPlease enable 'Allow access to manage all files' on the next screen.",
                    fontSize = 13.sp,
                    color = WowCream,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStoragePermissionDialog = false
                        StorageUtils.requestManageExternalStoragePermission(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WowBronze, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("OPEN SETTINGS", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStoragePermissionDialog = false }) {
                    Text("CANCEL", color = WowMuted)
                }
            },
            containerColor = WowStoneTop,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.border(3.dp, WowFrame, RoundedCornerShape(10.dp)),
        )
    }

    if (showAppUpdateDialog) {
        appUpdate?.let { update ->
            AlertDialog(
                onDismissRequest = {
                    if (!isDownloadingAppUpdate) showAppUpdateDialog = false
                },
                title = {
                    Text(
                        text = "App Update Available (v${update.version})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = WowGold,
                    )
                },
                text = {
                    Column {
                        if (update.notes.isNotBlank()) {
                            Text(
                                text = renderReleaseNotes(update.notes),
                                fontSize = 12.sp,
                                color = WowCream,
                                lineHeight = 16.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                                    .verticalScroll(rememberScrollState()),
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        if (isDownloadingAppUpdate) {
                            Text(
                                text = "Downloading: ${(appUpdateProgress * 100).toInt()}%",
                                fontSize = 12.sp,
                                color = WowGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { appUpdateProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = WowGold,
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = ::performAppUpdate,
                        enabled = !isDownloadingAppUpdate,
                        colors = ButtonDefaults.buttonColors(containerColor = WowBronze, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = when {
                                isDownloadingAppUpdate -> "DOWNLOADING..."
                                downloadedApk?.exists() == true -> "INSTALL NOW"
                                else -> "UPDATE NOW"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
                dismissButton = {
                    if (!isDownloadingAppUpdate) {
                        TextButton(onClick = { showAppUpdateDialog = false }) {
                            Text("LATER", color = WowMuted)
                        }
                    }
                },
                containerColor = WowStoneTop,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.border(3.dp, WowFrame, RoundedCornerShape(10.dp)),
            )
        }
    }

    if (showAppUpdatePermissionDialog) {
        AlertDialog(
            onDismissRequest = { showAppUpdatePermissionDialog = false },
            title = {
                Text(
                    text = "Install Permission Required",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = WowGold,
                )
            },
            text = {
                Text(
                    text = "Android requires permission to install apps from WoW Forever.\n\nPlease enable 'Allow from this source' on the next screen.",
                    fontSize = 13.sp,
                    color = WowCream,
                    lineHeight = 18.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAppUpdatePermissionDialog = false
                        pendingInstallPermission = true
                        AppUpdater.openInstallPermissionSettings(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WowBronze, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("OPEN SETTINGS", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAppUpdatePermissionDialog = false }) {
                    Text("CANCEL", color = WowMuted)
                }
            },
            containerColor = WowStoneTop,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.border(3.dp, WowFrame, RoundedCornerShape(10.dp)),
        )
    }
}

object GamePath {
    private const val PREFS = "wow_forever"
    private const val KEY_GAME_PATH = "game_path"

    // Forever keeps the original key so existing installs keep their saved folder.
    private fun pathKey(flavor: WowFlavor = WowFlavor.current) =
        if (flavor == WowFlavor.FOREVER) KEY_GAME_PATH else "${KEY_GAME_PATH}_${flavor.name.lowercase()}"

    private val defaultPath get() = File(Environment.getExternalStorageDirectory(), WowFlavor.current.defaultFolder)

    data class Status(
        val exeExists: Boolean = false,
        val exeName: String = "",
        val dataExists: Boolean = false,
        val buildInfoExists: Boolean = false,
        val product: String = "",
        val hasStorageAccess: Boolean = true,
    ) {
        val isWrongGame get() = buildInfoExists && product.isNotBlank() && product != TARGET_PRODUCT
        val isReady get() = exeExists && dataExists && buildInfoExists && hasStorageAccess && !isWrongGame
    }

    fun status(context: Context, path: String): Status {
        val root = File(path)
        val exe = WowFlavor.current.exeFile(root)
        return Status(
            exeExists = exe.exists(),
            exeName = exe.name,
            dataExists = File(root, "Data").listFiles()?.isNotEmpty() == true,
            buildInfoExists = File(root, BUILD_INFO).isFile,
            product = productOf(root).orEmpty(),
            hasStorageAccess = StorageUtils.hasStoragePermission(context, path),
        )
    }

    fun load(context: Context): String {
        WowFlavor.load(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getString(pathKey(), null)?.let(::File)
        // A single Battle.net-style folder can hold several products, so the other flavors' folders are candidates too.
        val others = WowFlavor.entries.mapNotNull { prefs.getString(pathKey(it), null)?.let(::File) }
        val usable = (listOfNotNull(saved, defaultPath) + others).firstOrNull { productOf(it) == TARGET_PRODUCT }
        return (usable ?: saved ?: defaultPath).absolutePath
    }

    fun save(context: Context, path: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(pathKey(), path).apply()
    }

    fun isReady(context: Context, path: String = load(context)): Boolean =
        path.isNotEmpty() && status(context, path).let { it.isReady && it.product == TARGET_PRODUCT }

    fun findGameRoot(picked: File): File? =
        sequenceOf(picked, picked.parentFile, File(picked, WowFlavor.current.defaultFolder), File(picked, "WoW Forever"), File(picked, "World of Warcraft"))
            .filterNotNull()
            .firstOrNull { File(it, BUILD_INFO).isFile }

    private fun productOf(root: File) = WowClientDownloader.readBuildInfo(File(root, BUILD_INFO))?.get("Product")
}

@Composable
private fun WowDivider() {
    Row(modifier = Modifier.fillMaxWidth(0.5f), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, WowFrame))))
        Box(Modifier.padding(horizontal = 8.dp).size(7.dp).rotate(45f).background(WowFrame))
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(WowFrame, Color.Transparent))))
    }
}

/** A dark stone panel in a gold frame. [accent] recolors the frame, e.g. red for a warning. */
@Composable
private fun WowPanel(
    accent: Color = WowFrame,
    innerTop: Color = WowStoneTop,
    innerBottom: Color = WowStoneBottom,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .wowPanelFrame(radius = 10.dp, accent = accent, innerTop = innerTop, innerBottom = innerBottom)
            .padding(4.dp),
        content = content,
    )
}

/** The per-game switches. They sit on one row and wrap onto a second only when the screen is too narrow. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LaunchSwitches(
    enabled: Boolean,
    buttonPad: Boolean,
    onButtonPad: (Boolean) -> Unit,
    forceGamepadUi: Boolean,
    onForceGamepadUi: (Boolean) -> Unit,
    r3Toggle: Boolean,
    onR3Toggle: (Boolean) -> Unit,
) {
    @Composable
    fun Item(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        WowBevelButton(
            onClick = { onChange(!checked) },
            enabled = enabled,
            glow = checked,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(if (checked) Color(0xFFFFD76A) else Color(0xFF3A2C14), CircleShape)
                    .border(1.dp, Color.Black, CircleShape),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = label, fontSize = 12.sp, fontFamily = FontFamily.Serif, color = if (checked) Color(0xFFFFEFC0) else WowMuted, maxLines = 1, softWrap = false)
        }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    ) {
        Item("Action button pad", buttonPad, onButtonPad)
        Item("Force gamepad UI", forceGamepadUi, onForceGamepadUi)
        Item("R3 toggles mouse / camera", r3Toggle, onR3Toggle)
    }
}

@Composable
private fun FlavorSelector(selected: WowFlavor, enabled: Boolean, onSelect: (WowFlavor) -> Unit) {
    // Top row: Forever, Retail, Classic. Tapping Classic opens a second row with the three Classic products.
    val top = listOf(WowFlavor.FOREVER, WowFlavor.RETAIL, WowFlavor.CLASSIC_ERA)
    val classic = listOf(WowFlavor.CLASSIC_ERA, WowFlavor.CLASSIC_ANNIVERSARY, WowFlavor.CLASSIC_MOP)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(if (enabled) 1f else 0.5f)) {
        FlavorButtonRow(
            items = top,
            text = { if (it.isClassic) "CLASSIC" else it.shortName.uppercase() },
            isSelected = { if (it.isClassic) selected.isClassic else it == selected },
            enabled = enabled,
            onSelect = { if (it.isClassic && selected.isClassic) Unit else onSelect(it) },
        )
        if (selected.isClassic) {
            Spacer(modifier = Modifier.height(6.dp))
            FlavorButtonRow(
                items = classic,
                text = { it.shortName.uppercase() },
                isSelected = { it == selected },
                enabled = enabled,
                onSelect = onSelect,
            )
        }
    }
}

@Composable
private fun FlavorButtonRow(
    items: List<WowFlavor>,
    text: (WowFlavor) -> String,
    isSelected: (WowFlavor) -> Boolean,
    enabled: Boolean,
    onSelect: (WowFlavor) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { flavor ->
            val selected = isSelected(flavor)
            WowBevelButton(
                onClick = { onSelect(flavor) },
                enabled = enabled,
                glow = selected,
                radius = 8.dp,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                faceTop = if (selected) WowBronze else WowFaceTop,
                faceBottom = if (selected) Color(0xFF462C0C) else WowFaceBottom,
            ) {
                Text(
                    text(flavor),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = if (selected) Color(0xFFFFECB4) else WowMuted,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, color: Color) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Serif,
        letterSpacing = 3.sp,
        color = color,
    )
}

@Composable
private fun PrimaryButton(text: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .height(56.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .wowBevel(
                radius = 10.dp,
                stroke = 3.dp,
                pressed = pressed && enabled,
                glow = enabled,
                focused = focused && enabled,
                faceTop = WowCrimsonTop,
                faceBottom = WowCrimsonBottom,
                edgeLight = Color(0xFFFFE08A),
                edgeDark = Color(0xFFA57A28),
            )
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = Color(0xFFFFECB4))
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif,
            letterSpacing = 2.sp,
            color = Color(0xFFFFECB4),
        )
    }
}

@Composable
private fun LinkButton(text: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    WowBevelButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = WowGold)
        Spacer(modifier = Modifier.width(6.dp))
        Text(text, fontSize = 12.sp, fontFamily = FontFamily.Serif, color = WowCream, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun CheckItem(label: String, ready: Boolean, warning: Boolean = false) {
    // Green: ready. Yellow: not ready, but it doesn't stop you playing. Red: not ready and blocks Play.
    val yellow = !ready && warning
    val gem = when {
        ready -> Color(0xFF4F9A3C)
        yellow -> Color(0xFFD9A441)
        else -> Color(0xFFB13A2A)
    }
    val gemRim = when {
        ready -> Color(0xFF1D3A16)
        yellow -> Color(0xFF6B4E14)
        else -> Color(0xFF4A1710)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth(0.49f)
            .wowSlot()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .drawBehind {
                    // A soft glow around the gem.
                    drawCircle(color = gem.copy(alpha = 0.28f), radius = size.minDimension * 0.95f)
                }
                .background(gem, CircleShape)
                .border(2.dp, gemRim, CircleShape),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, fontSize = 11.sp, lineHeight = 13.sp, color = if (ready) WowCream else Color(0xFFE0A050))
    }
}

/** The 12-button action bar pad on the second display. On by default; the launcher switch turns it off. */
private object ButtonPad {
    private const val PREFS = "wow_forever"

    // Per game, so each flavor remembers its own switches. The pad is on for every game by default.
    private fun padKey(flavor: WowFlavor) = "button_pad_${flavor.name}"
    private fun gamepadKey(flavor: WowFlavor) = "force_gamepad_ui_${flavor.name}"

    fun isEnabled(context: Context, flavor: WowFlavor) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(padKey(flavor), true)

    fun setEnabled(context: Context, flavor: WowFlavor, enabled: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(padKey(flavor), enabled).apply()

    /** On: the launcher writes the gamepad lines into Config.wtf each launch. Off: it leaves them alone. */
    fun forceGamepadUi(context: Context, flavor: WowFlavor) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(gamepadKey(flavor), false)

    private fun r3Key(flavor: WowFlavor) = "r3_toggle_${flavor.name}"

    /** Whether R3 switches between mouse and camera for this game. On by default. */
    fun r3Toggle(context: Context, flavor: WowFlavor) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(r3Key(flavor), true)

    /** Saves the choice for [flavor] and, since the controller reads the pad setting, applies it now. */
    fun setR3Toggle(context: Context, flavor: WowFlavor, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(r3Key(flavor), enabled).apply()
        PadSettings.init(context)
        PadSettings.set(PadSettings.R3_TOGGLE, enabled)
    }

    fun setForceGamepadUi(context: Context, flavor: WowFlavor, enabled: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(gamepadKey(flavor), enabled).apply()
}

private class StorageAccessDeniedException(cause: Throwable) : Exception(cause)

private fun Throwable.isPermissionDenied() =
    message?.let { "EPERM" in it || "Operation not permitted" in it } == true

private const val DEFAULT_DRIVER = "Turnip-WoW-scheduler-test"
private const val ADRENO_8XX_DRIVER = "Turnip-V32-RP6sched"
private const val PROTON_VERSION = "proton-11.0-90624-arm64ec"
private const val DXVK_VERSION = "2.4.1-wow-aarch64-test"

private data class GpuProfile(val driver: String, val tuDebug: String, val screenSize: String, val label: String, val edition: String) {
    companion object {
        fun detect(context: Context) = if (isAdreno8xxDevice(context)) {
            GpuProfile(ADRENO_8XX_DRIVER, "noconform,sysmem", "1280x720", "Adreno 8xx", "Snapdragon 8 Elite / Adreno 8xx")
        } else {
            GpuProfile(DEFAULT_DRIVER, "noconform", "1920x1080", "Adreno 740", "Snapdragon 8 Series / Adreno 740")
        }

        private fun isAdreno8xxDevice(context: Context): Boolean {
            if (GPUInformation.isAdreno8Elite(context)) return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val soc = Build.SOC_MODEL
                if (soc.contains("SM8750", ignoreCase = true) || soc.contains("SM8850", ignoreCase = true)) return true
            }
            return Build.HARDWARE.contains("sun", ignoreCase = true)
        }
    }
}

private fun prepareLaunch(context: Context, gameRoot: File, gpu: GpuProfile, onStatus: (String) -> Unit): String {
    installBundledComponents(context, onStatus)

    check(File(gameRoot, BUILD_INFO).exists()) { "Missing $BUILD_INFO in $gameRoot. Copy it from your WoW install." }
    try {
        PadSettings.init(context)
        PadSettings.launchProfile(WowFlavor.current.name).takeIf { it > 0 }?.let { PadSettings.loadProfile(it) }
        PadSettings.set(PadSettings.R3_TOGGLE, ButtonPad.r3Toggle(context, WowFlavor.current))
        ensureGameConfig(gameRoot, if (ButtonPad.forceGamepadUi(context, WowFlavor.current)) 0 else 1)
    } catch (e: Exception) {
        if (e.isPermissionDenied()) throw StorageAccessDeniedException(e)
        throw e
    }

    val flavor = WowFlavor.current
    if (BattleNetSignIn.autoLoginEnabled(context)) {
        BattleNetSignIn.load(context)?.let { login ->
            BattleNetSignIn.writeLoginFile(gameRoot, login)
        }
    } else {
        BattleNetSignIn.removeLoginFile(gameRoot)
    }
    if (!flavor.exeFile(gameRoot).exists()) {
        try {
            WowClientDownloader.download(gameRoot, onStatus)
        } catch (e: Exception) {
            if (!flavor.exeFile(gameRoot).exists()) throw IllegalStateException("Couldn't download the ${flavor.label} client: ${e.message}", e)
            Timber.w(e, "Client update check failed, launching the existing ${flavor.label} client")
        }
    }
    val arm64Exe = flavor.exeFile(gameRoot)
    check(arm64Exe.exists()) { "No ARM64 client in ${arm64Exe.parent} after download." }

    onStatus("Configuring ${gpu.label} container...")
    val containerManager = ContainerManager(context)
    val config = containerConfig(gameRoot, gpu, arm64Exe.name, gpu.screenSize)
    val existing = containerManager.getContainerById(CONTAINER_ID)
    if (existing == null) {
        onStatus("Creating prefix environment (first boot)...")
        containerManager.createContainer(CONTAINER_ID, config)
    } else {
        existing.loadData(config)
    }
    val container = checkNotNull(containerManager.getContainerById(CONTAINER_ID)) { "Container creation failed. Check system storage and logs." }
    // Second display (if any) shows the 12-button action bar pad when its switch is on.
    // Frame generation switch from the launcher; it only takes effect when a Lossless.dll has been provided.
    container.putExtra(LsfgVkManager.EXTRA_ARMED, LsfgVkManager.userEnabled(context).toString())
    container.setExternalDisplayMode(
        if (ButtonPad.isEnabled(context, WowFlavor.current)) Container.EXTERNAL_DISPLAY_MODE_BUTTONS
        else Container.EXTERNAL_DISPLAY_MODE_OFF,
    )
    container.saveData()
    return CONTAINER_ID
}

private fun containerConfig(gameRoot: File, gpu: GpuProfile, exeName: String, screenSize: String): JSONObject {
    val samsungEnv = if (Build.MANUFACTURER.equals("samsung", ignoreCase = true)) " FD_DEV_FEATURES=enable_tp_ubwc_flag_hint=1" else ""
    val envVars = "WRAPPER_MAX_IMAGE_COUNT=0 ZINK_DESCRIPTORS=lazy ZINK_DEBUG=compact,deck_emu MESA_SHADER_CACHE_DISABLE=false MESA_SHADER_CACHE_MAX_SIZE=512MB mesa_glthread=true WINEESYNC=0 MESA_VK_WSI_PRESENT_MODE=mailbox TU_DEBUG=${gpu.tuDebug} VKD3D_SHADER_MODEL=6_0 PULSE_LATENCY_MSEC=144$samsungEnv"
    return JSONObject().apply {
        put("id", CONTAINER_ID)
        put("name", "WoW Forever")
        put("screenSize", screenSize)
        put("envVars", envVars)
        put("graphicsDriver", "Wrapper")
        put("graphicsDriverVersion", gpu.driver)
        put("graphicsDriverConfig", "version=${gpu.driver},adrenotoolsTurnip=1,resourceType=buffer,bcnEmulation=auto,quality=high")
        put("displayRenderer", "vulkan")
        put("dxwrapper", "dxvk-$DXVK_VERSION-1")
        put("dxwrapperConfig", "version=$DXVK_VERSION-1")
        put("wineVersion", "$PROTON_VERSION-1")
        put("containerVariant", "bionic")
        put("fexcoreVersion", "2609-0")
        put("drives", "D:/storage/emulated/0/DownloadE:/data/data/app.aynthorwow/storageG:${gameRoot.path}")
        put("executablePath", "G:\\$FLAVOR_DIR\\$exeName")
        put("execArgs", "-d3d11")
        put("showFPS", true)
        put("startupSelection", Container.STARTUP_SELECTION_AGGRESSIVE.toInt())
        put("wow64Mode", true)
        put("wincomponents", "direct3d=0,directsound=0,directinput8=0,directinput=0,directmusic=0,directshow=0,directplay=0,vcrun2010=0,wmdecoder=0,opengl=0")
    }
}

private val CONFIG_DEFAULTS get() = linkedMapOf(
    "portal" to "\"${WowFlavor.current.activePortal}\"",
    "agentUID" to "\"$TARGET_PRODUCT\"",
    "gxApi" to "\"D3D11\"",
    "textLocale" to "\"enUS\"",
    "audioLocale" to "\"enUS\"",
    "gxMaximize" to "\"1\"",
    "gxWindowedResolution" to "\"1920x1080\"",
    "graphicsQuality" to "\"0\"",
    "ResampleQuality" to "\"0\"",
    "RenderScale" to "\"1\"",
    "farclip" to "\"1200\"",
    "horizonClip" to "\"1200\"",
    "RAIDfarclip" to "\"1200\"",
    "RAIDhorizonClip" to "\"1200\"",
    "shadowMode" to "\"0\"",
    "graphicsShadowQuality" to "\"0\"",
    "raidGraphicsShadowQuality" to "\"0\"",
    "worldBaseMip" to "\"0\"",
    "RAIDworldBaseMip" to "\"0\"",
    "graphicsTextureResolution" to "\"2\"",
    "raidGraphicsTextureResolution" to "\"2\"",
    "componentTextureLevel" to "\"0\"",
    "RAIDcomponentTextureLevel" to "\"0\"",
    "entityShadowFadeScale" to "\"0\"",
    "refraction" to "\"0\"",
    "groundEffectDensity" to "\"16\"",
    "GamePadEnable" to "\"1\"",
    "InputDeviceInterfaceStyle" to "\"1\"",
)

private val ALWAYS_FORCED_CONFIG_KEYS get() =
    listOf("gxApi", "RenderScale", "ResampleQuality") + if (WowFlavor.current.hasRegion) listOf("portal") else emptyList()
private val GAMEPAD_CONFIG_KEYS = listOf("GamePadEnable", "InputDeviceInterfaceStyle")

private val LEGACY_CONFIG_VALUES = mapOf(
    "farclip" to "\"3000\"",
    "horizonClip" to "\"3000\"",
    "RAIDfarclip" to "\"3000\"",
    "RAIDhorizonClip" to "\"3000\"",
    "worldBaseMip" to "\"2\"",
    "RAIDworldBaseMip" to "\"2\"",
    "graphicsTextureResolution" to "\"0\"",
    "raidGraphicsTextureResolution" to "\"0\"",
    "componentTextureLevel" to "\"1\"",
    "RAIDcomponentTextureLevel" to "\"1\"",
)

/** [gamepadMode]: 0 = force gamepad UI on, 1 = leave the player's lines alone, 2 = force off. */
private fun ensureGameConfig(root: File, gamepadMode: Int) {
    val defaults = CONFIG_DEFAULTS.also { d ->
        when (gamepadMode) {
            2 -> GAMEPAD_CONFIG_KEYS.forEach { d[it] = "\"0\"" }
            // Leave alone: also never add the lines when they're missing. WoW drops settings that are back at
            // their default from Config.wtf, so turning the gamepad UI off in-game removes these lines, and
            // adding them back as "1" would switch it on again at every launch.
            1 -> GAMEPAD_CONFIG_KEYS.forEach { d.remove(it) }
        }
    }
    val forcedKeys = if (gamepadMode == 1) ALWAYS_FORCED_CONFIG_KEYS else ALWAYS_FORCED_CONFIG_KEYS + GAMEPAD_CONFIG_KEYS
    val flavorDir = File(root, FLAVOR_DIR)
    flavorDir.mkdirs()
    val flavorInfo = File(flavorDir, ".flavor.info")
    if (!flavorInfo.exists()) {
        flavorInfo.writeText("Product Flavor!STRING:0\n$TARGET_PRODUCT\n")
    }
    val configWtf = File(flavorDir, "WTF/Config.wtf")
    if (!configWtf.exists()) {
        configWtf.parentFile?.mkdirs()
        configWtf.writeText(defaults.entries.joinToString("\n") { "SET ${it.key} ${it.value}" } + "\n")
        return
    }

    val original = configWtf.readLines().filterNot { it.startsWith("SET ResampleSharpness", ignoreCase = true) }
    val existingKeys = mutableSetOf<String>()
    val updated = original.map { line ->
        val parts = line.takeIf { it.startsWith("SET ", ignoreCase = true) }?.removePrefix("SET ")?.trim()?.split(" ", limit = 2)
        if (parts?.size != 2) return@map line
        val (key, value) = parts
        existingKeys.add(key)
        val forcedKey = forcedKeys.firstOrNull { it.equals(key, ignoreCase = true) }
        when {
            forcedKey != null && value != defaults.getValue(forcedKey) -> "SET $forcedKey ${defaults.getValue(forcedKey)}"
            LEGACY_CONFIG_VALUES[key] == value -> "SET $key ${defaults.getValue(key)}"
            else -> line
        }
    } + defaults.filterKeys { it !in existingKeys }.map { (k, v) -> "SET $k $v" }

    if (updated != original) {
        configWtf.writeText(updated.joinToString("\n") + "\n")
    }
}

private fun installBundledComponents(context: Context, onStatus: (String) -> Unit) {
    installDriver(context, DEFAULT_DRIVER, "turnip-wow-scheduler-test.zip", onStatus)
    installDriver(context, ADRENO_8XX_DRIVER, "turnip-V32-RP6sched.zip", onStatus)

    val protonDir = File(ImageFs.getSharedProtonDir(context), PROTON_VERSION)
    if (!File(protonDir, "profile.json").exists() || !File(protonDir, "bin/wine").exists()) {
        onStatus("Extracting Proton 11 ARM64EC (takes ~10s)...")
        check(extractBundledWcp(context, "$PROTON_VERSION.wcp", protonDir)) { "Failed to extract Proton or graphics components." }
        File(protonDir, "bin").listFiles()?.forEach {
            it.setExecutable(true, false)
            it.setReadable(true, false)
        }
    }

    val dxvkDir = File(ContentsManager.getContentTypeDir(context, ContentProfile.ContentType.CONTENT_TYPE_DXVK), DXVK_VERSION)
    if (!File(dxvkDir, "profile.json").exists()) {
        onStatus("Extracting DXVK ARM64...")
        if (!extractBundledWcp(context, "dxvk-$DXVK_VERSION.wcp", dxvkDir)) Timber.e("Failed to extract DXVK")
    }

    ImageFsInstaller.ensureBionicLib(context, ImageFs.find(context).rootDir)
    ContentsManager(context).syncContents()
}

private fun installDriver(context: Context, driverName: String, assetZip: String, onStatus: (String) -> Unit) {
    val driverDir = File(context.filesDir, "contents/adrenotools/$driverName")
    if (File(driverDir, "meta.json").exists()) return
    onStatus("Installing $driverName driver...")
    driverDir.mkdirs()
    if (!FileUtils.extractZipFromAssets(context, "bundled_components/$assetZip", driverDir)) {
        Timber.e("Error extracting driver $driverName from $assetZip")
    }
}

private fun extractBundledWcp(context: Context, assetName: String, destination: File): Boolean {
    destination.mkdirs()
    return TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, context, "bundled_components/$assetName", destination)
}
