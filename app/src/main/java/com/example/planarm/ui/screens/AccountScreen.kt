package com.example.planarm.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.planarm.BuildConfig
import com.example.planarm.CrashReporter
import com.example.planarm.data.auth.SignInException
import com.example.planarm.data.cloud.CloudSyncManager
import com.example.planarm.data.preferences.AccountProfile
import com.example.planarm.data.preferences.AppSettings
import com.example.planarm.data.preferences.AudioQuality
import com.example.planarm.ui.components.GlassSurface
import com.example.planarm.ui.library.ConfirmDialog
import com.example.planarm.ui.library.PlaylistNameDialog
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.theme.LocalHazeState
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarDivider
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary
import com.example.planarm.ui.util.AmbientColors
import com.example.planarm.ui.util.extractAmbientColors
import dev.chrisbanes.haze.hazeSource
import java.io.File

private val GoogleButtonText = Color(0xFF1F1F1F)
private val GoogleButtonBorder = Color(0xFF747775)
private val SignOutRed = Color(0xFFFF8A7A)
private val SwitchOff = Color(0xFF3A3C46)

/**
 * Halaman Akun: masuk dengan Google, profil, ringkasan koleksi, dan pengaturan
 * (kualitas audio, efek kaca, unduhan). Dua keadaan: belum masuk dan sudah masuk.
 */
@Composable
fun AccountScreen(
    viewModel: MainViewModel,
    onClose: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val account = viewModel.account
    val context = LocalContext.current
    val profile by account.profile.collectAsState()
    val settings by account.settings.collectAsState()
    val subscribedArtists by viewModel.subscribedArtists.collectAsState()
    val playlists by viewModel.library.playlists.collectAsState()
    val downloads by viewModel.library.downloads.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    var isSigningIn by remember { mutableStateOf(false) }
    var crashReport by remember { mutableStateOf(CrashReporter.read(context)) }
    var showCrashReport by remember { mutableStateOf(false) }

    // Gradasi latar mengikuti warna foto profil. Kuncinya memuat waktu ubah file, supaya
    // foto baru yang disimpan di jalur yang sama tetap memicu pengambilan warna ulang.
    val photoModel = profile?.photoModel
    val photoKey = when (photoModel) {
        is File -> "${photoModel.path}:${photoModel.lastModified()}"
        else -> photoModel?.toString()
    }
    var ambientColors by remember { mutableStateOf(AmbientColors.Neutral) }
    LaunchedEffect(photoKey) {
        ambientColors = if (photoModel == null) {
            AmbientColors.Accent
        } else {
            extractAmbientColors(context, photoModel) ?: AmbientColors.Accent
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            account.setPhoto(uri) { ok ->
                if (!ok) Toast.makeText(context, "Foto itu tidak bisa dipakai.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    AccountScreenContent(
        profile = profile,
        settings = settings,
        subscriptionCount = subscribedArtists.size,
        playlistCount = playlists.size,
        downloadCount = downloads.size,
        isSigningIn = isSigningIn,
        isGoogleConfigured = account.isGoogleConfigured,
        syncStatus = syncStatus,
        versionName = BuildConfig.VERSION_NAME,
        versionCodename = BuildConfig.VERSION_CODENAME,
        ambientColors = ambientColors,
        onClose = onClose,
        onSignIn = {
            val activity = context.findActivity()
            if (activity == null) {
                Toast.makeText(context, "Tidak bisa membuka layar masuk.", Toast.LENGTH_SHORT).show()
            } else {
                isSigningIn = true
                account.signIn(activity) { result ->
                    isSigningIn = false
                    result.onSuccess { info ->
                        info.cloudError?.let { message ->
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    }
                    result.onFailure { error ->
                        val signInError = error as? SignInException
                        if (signInError?.cancelled != true) {
                            Toast.makeText(
                                context,
                                signInError?.userMessage ?: error.message ?: "Gagal masuk.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
        },
        onSignOut = {
            account.signOut()
            Toast.makeText(context, "Kamu sudah keluar.", Toast.LENGTH_SHORT).show()
        },
        onPickPhoto = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onRenameProfile = { name -> account.setDisplayName(name) },
        onAudioQualityChange = { account.setAudioQuality(it) },
        onGlassEffectChange = { account.setGlassEffect(it) },
        onOpenDownloads = onOpenDownloads,
        onShowCrashReport = if (crashReport != null) ({ showCrashReport = true }) else null
    )

    val report = crashReport
    if (showCrashReport && report != null) {
        AlertDialog(
            onDismissRequest = { showCrashReport = false },
            containerColor = PlanarSurface,
            title = {
                Text(
                    text = "Laporan crash terakhir",
                    color = PlanarTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = report,
                        color = PlanarTextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Laporan crash PlanarM")
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    context.startActivity(
                        Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }) {
                    Text("Bagikan", color = PlanarAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        CrashReporter.clear(context)
                        crashReport = null
                        showCrashReport = false
                    }) {
                        Text("Hapus", color = PlanarTextSecondary)
                    }
                    TextButton(onClick = { showCrashReport = false }) {
                        Text("Tutup", color = PlanarTextSecondary)
                    }
                }
            }
        )
    }
}

@Composable
fun AccountScreenContent(
    profile: AccountProfile?,
    settings: AppSettings,
    subscriptionCount: Int,
    playlistCount: Int,
    downloadCount: Int,
    isSigningIn: Boolean,
    isGoogleConfigured: Boolean,
    versionName: String,
    versionCodename: String = "",
    onClose: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onPickPhoto: () -> Unit,
    onRenameProfile: (String) -> Unit,
    onAudioQualityChange: (AudioQuality) -> Unit,
    onGlassEffectChange: (Boolean) -> Unit,
    onOpenDownloads: () -> Unit,
    syncStatus: CloudSyncManager.Status = CloudSyncManager.Status(),
    ambientColors: AmbientColors = AmbientColors.Accent,
    onShowCrashReport: (() -> Unit)? = null
) {
    val hazeState = LocalHazeState.current
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var showQualityDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlanarBackground)
    ) {
        // Latar gradasi yang mengikuti warna foto profil; kartu kaca di atasnya ikut memburamkan latar ini.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
        ) {
            AccountBackdrop(ambientColors)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = topInset + 12.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AccountHeader(onClose = onClose)

            if (profile == null) {
                SignedOutHero(
                    isSigningIn = isSigningIn,
                    isGoogleConfigured = isGoogleConfigured,
                    onSignIn = onSignIn,
                    onContinueWithoutSignIn = onClose
                )
                Spacer(modifier = Modifier.height(24.dp))
            } else {
                SignedInHero(
                    profile = profile,
                    syncStatus = syncStatus,
                    subscriptionCount = subscriptionCount,
                    playlistCount = playlistCount,
                    downloadCount = downloadCount,
                    onPickPhoto = onPickPhoto,
                    onEditProfile = { showNameDialog = true }
                )
                Spacer(modifier = Modifier.height(20.dp))
            }

            Text(
                text = "Pengaturan",
                color = PlanarTextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, bottom = 10.dp)
            )

            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsRow(
                        icon = Icons.Outlined.GraphicEq,
                        label = "Kualitas audio",
                        showDivider = true,
                        onClick = { showQualityDialog = true }
                    ) {
                        ValueWithChevron(settings.audioQuality.label)
                    }
                    SettingsRow(
                        icon = Icons.Outlined.Diamond,
                        label = "Efek kaca",
                        showDivider = true,
                        onClick = { onGlassEffectChange(!settings.glassEffect) }
                    ) {
                        GlassSwitch(
                            checked = settings.glassEffect,
                            onCheckedChange = onGlassEffectChange,
                            label = "Efek kaca"
                        )
                    }
                    SettingsRow(
                        icon = Icons.Outlined.Download,
                        label = "Unduhan",
                        showDivider = true,
                        onClick = onOpenDownloads
                    ) {
                        ValueWithChevron(value = null)
                    }
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        label = "Versi",
                        showDivider = false,
                        onClick = {}
                    ) {
                        Text(
                            text = formatVersion(versionName, versionCodename),
                            color = PlanarTextSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (profile != null) {
                Spacer(modifier = Modifier.height(14.dp))
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    SettingsRow(
                        icon = Icons.AutoMirrored.Outlined.Logout,
                        label = "Keluar",
                        showDivider = false,
                        tint = SignOutRed,
                        labelColor = SignOutRed,
                        onClick = { showSignOutDialog = true }
                    ) {}
                }
            }

            Text(
                text = "PlanarM ${formatVersion(versionName, versionCodename)}",
                color = PlanarTextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 24.dp)
            )

            if (onShowCrashReport != null) {
                TextButton(onClick = onShowCrashReport) {
                    Text(
                        text = "Lihat laporan crash terakhir",
                        color = SignOutRed,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showQualityDialog) {
        AudioQualityDialog(
            current = settings.audioQuality,
            onSelect = {
                onAudioQualityChange(it)
                showQualityDialog = false
            },
            onDismiss = { showQualityDialog = false }
        )
    }

    if (showNameDialog && profile != null) {
        PlaylistNameDialog(
            title = "Edit profil",
            confirmLabel = "Simpan",
            initialName = profile.displayName,
            placeholder = "Nama tampilan",
            onConfirm = { name ->
                showNameDialog = false
                onRenameProfile(name)
            },
            onDismiss = { showNameDialog = false }
        )
    }

    if (showSignOutDialog) {
        ConfirmDialog(
            title = "Keluar dari akun?",
            message = "Profil di perangkat ini akan dihapus. Lagu disukai, daftar putar, dan unduhanmu tidak ikut terhapus.",
            confirmLabel = "Keluar",
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false }
        )
    }
}

/**
 * Gradasi latar yang mengikuti warna foto profil. Memenuhi seluruh lebar dan tinggi layar
 * (tanpa offset dan tanpa tepi keras, jadi tidak ada lagi sisa kosong di salah satu sisi),
 * dengan cahaya lembut tepat di tengah layar di belakang foto.
 */
@Composable
private fun AccountBackdrop(colors: AmbientColors) {
    val primary by animateColorAsState(
        targetValue = colors.primary,
        animationSpec = tween(durationMillis = 600),
        label = "AccountAmbientPrimary"
    )
    val secondary by animateColorAsState(
        targetValue = colors.secondary,
        animationSpec = tween(durationMillis = 600),
        label = "AccountAmbientSecondary"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to primary.copy(alpha = 0.62f),
                    0.35f to secondary.copy(alpha = 0.30f),
                    0.70f to secondary.copy(alpha = 0f)
                )
            )
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.34f), primary.copy(alpha = 0f)),
                        center = Offset(size.width / 2f, 165.dp.toPx()),
                        radius = size.width * 0.75f
                    )
                )
            }
    )
}

@Composable
private fun AccountHeader(onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(modifier = Modifier.width(84.dp))
        Text(
            text = "Akun",
            color = PlanarTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        GlassSurface(
            modifier = Modifier
                .width(84.dp)
                .height(40.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Selesai",
                    color = PlanarAccent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SignedOutHero(
    isSigningIn: Boolean,
    isGoogleConfigured: Boolean,
    onSignIn: () -> Unit,
    onContinueWithoutSignIn: () -> Unit
) {
    Spacer(modifier = Modifier.height(36.dp))
    GlassSurface(
        modifier = Modifier.size(104.dp),
        shape = CircleShape
    ) {
        Icon(
            imageVector = Icons.Outlined.Person,
            contentDescription = null,
            tint = Color(0xFFC4C6D2),
            modifier = Modifier.size(52.dp)
        )
    }
    Text(
        text = "Masuk ke PlanarM",
        color = PlanarTextPrimary,
        fontSize = 26.sp,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 20.dp)
    )
    Text(
        text = "Masuk dengan akun Google untuk menyimpan profil dan langgananmu.",
        color = Color(0xFFC4C6D2),
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .padding(top = 8.dp)
            .widthIn(max = 300.dp)
    )

    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
            .height(52.dp)
            .clip(shape)
            .background(Color.White)
            .border(1.dp, GoogleButtonBorder, shape)
            .clickable(enabled = !isSigningIn, role = Role.Button, onClick = onSignIn)
            .semantics { contentDescription = "Masuk dengan Google" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isSigningIn) {
            CircularProgressIndicator(
                color = GoogleButtonText,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp)
            )
        } else {
            GoogleLogo(logoSize = 22.dp)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "Masuk dengan Google",
            color = GoogleButtonText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
    }

    if (!isGoogleConfigured) {
        Text(
            text = "Masuk dengan Google belum dikonfigurasi di versi ini.",
            color = PlanarTextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
    }

    TextButton(
        onClick = onContinueWithoutSignIn,
        modifier = Modifier
            .padding(top = 8.dp)
            .height(44.dp)
    ) {
        Text(
            text = "Lanjutkan tanpa masuk",
            color = PlanarAccent,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SignedInHero(
    profile: AccountProfile,
    syncStatus: CloudSyncManager.Status,
    subscriptionCount: Int,
    playlistCount: Int,
    downloadCount: Int,
    onPickPhoto: () -> Unit,
    onEditProfile: () -> Unit
) {
    Spacer(modifier = Modifier.height(28.dp))
    Box(modifier = Modifier.size(96.dp)) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val photo = profile.photoModel
            if (photo != null) {
                AsyncImage(
                    model = photo,
                    contentDescription = "Foto profil ${profile.displayName}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = profile.displayName.trim().firstOrNull()?.uppercase() ?: "?",
                    color = PlanarTextPrimary,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 2.dp, y = 2.dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(PlanarBackground)
                .padding(2.dp)
                .clip(CircleShape)
                .background(PlanarAccent)
                .clickable(role = Role.Button, onClick = onPickPhoto)
                .semantics { contentDescription = "Ubah foto profil" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.PhotoCamera,
                contentDescription = null,
                tint = Color(0xFF1A0D06),
                modifier = Modifier.size(18.dp)
            )
        }
    }

    Text(
        text = profile.displayName,
        color = PlanarTextPrimary,
        fontSize = 24.sp,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 16.dp)
    )
    Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GoogleLogo(logoSize = 16.dp)
        Text(
            text = profile.email,
            color = Color(0xFFC4C6D2),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }

    Text(
        text = when {
            syncStatus.error != null -> syncStatus.error
            syncStatus.active -> "Lagu disukai, riwayat, dan daftar putar disinkronkan ke akunmu"
            else -> "Sinkron cloud belum tersambung"
        },
        color = if (syncStatus.error != null) SignOutRed else PlanarTextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 10.dp)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinePill(text = "Ubah foto", onClick = onPickPhoto, modifier = Modifier.weight(1f))
        OutlinePill(text = "Edit profil", onClick = onEditProfile, modifier = Modifier.weight(1f))
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp),
        shape = RoundedCornerShape(24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 18.dp)
        ) {
            StatItem("Langganan", subscriptionCount, Modifier.weight(1f))
            StatItem("Daftar putar", playlistCount, Modifier.weight(1f))
            StatItem("Unduhan", downloadCount, Modifier.weight(1f))
        }
    }
}

@Composable
private fun OutlinePill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = PlanarTextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun StatItem(label: String, count: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            color = PlanarTextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = label,
            color = PlanarTextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/** "v0.6.0 · Berrylium"; tanpa codename hanya "v0.6.0". */
private fun formatVersion(versionName: String, codename: String): String =
    if (codename.isBlank()) "v$versionName" else "v$versionName · $codename"

@Composable
private fun SettingsRow(
    icon: ImageVector,
    label: String,
    showDivider: Boolean,
    onClick: () -> Unit,
    tint: Color = PlanarAccent,
    labelColor: Color = PlanarTextPrimary,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
                .padding(end = 16.dp)
                .drawBehind {
                    if (showDivider) {
                        drawLine(
                            color = PlanarDivider,
                            start = Offset(0f, size.height - 0.5f),
                            end = Offset(size.width, size.height - 0.5f),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = labelColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            trailing()
        }
    }
}

@Composable
private fun ValueWithChevron(value: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (value != null) {
            Text(
                text = value,
                color = PlanarTextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = PlanarTextSecondary,
            modifier = Modifier
                .padding(start = 4.dp)
                .size(18.dp)
        )
    }
}

/** Sakelar gaya desain: 51x31dp, oranye saat aktif. */
@Composable
private fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String
) {
    val knobOffset by animateDpAsState(targetValue = if (checked) 22.dp else 2.dp, label = "knob")
    Box(
        modifier = Modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) PlanarAccent else SwitchOff)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics { contentDescription = label }
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobOffset, y = 2.dp)
                .size(27.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
private fun AudioQualityDialog(
    current: AudioQuality,
    onSelect: (AudioQuality) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PlanarSurface,
        title = {
            Text(
                text = "Kualitas audio",
                color = PlanarTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column {
                Text(
                    text = "Berlaku untuk streaming dan unduhan berikutnya.",
                    color = PlanarTextSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                AudioQuality.entries.forEach { quality ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.RadioButton) { onSelect(quality) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = quality == current,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = PlanarAccent,
                                unselectedColor = PlanarTextSecondary
                            )
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = quality.label,
                                color = PlanarTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = quality.description,
                                color = PlanarTextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = PlanarAccent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

// Logo "G" Google (jalur SVG yang sama dengan desain), digambar lewat Canvas.
private val GOOGLE_LOGO_PATHS = listOf(
    "M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z" to Color(0xFFEA4335),
    "M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z" to Color(0xFF4285F4),
    "M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z" to Color(0xFFFBBC05),
    "M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z" to Color(0xFF34A853)
)

@Composable
private fun GoogleLogo(logoSize: Dp) {
    val paths = remember {
        GOOGLE_LOGO_PATHS.map { (data, color) -> PathParser().parsePathString(data).toPath() to color }
    }
    Canvas(modifier = Modifier.size(logoSize)) {
        val factor = size.width / 48f
        scale(scaleX = factor, scaleY = factor, pivot = Offset.Zero) {
            paths.forEach { (path, color) -> drawPath(path, color) }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val previewProfile = AccountProfile(
    googleName = "Nama Pengguna",
    email = "nama@gmail.com",
    googlePhotoUrl = null
)

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun AccountSignedOutPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        AccountScreenContent(
            profile = null,
            settings = AppSettings(),
            subscriptionCount = 0,
            playlistCount = 0,
            downloadCount = 0,
            isSigningIn = false,
            isGoogleConfigured = true,
            versionName = "0.5.1",
            onClose = {},
            onSignIn = {},
            onSignOut = {},
            onPickPhoto = {},
            onRenameProfile = {},
            onAudioQualityChange = {},
            onGlassEffectChange = {},
            onOpenDownloads = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun AccountSignedInPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        AccountScreenContent(
            profile = previewProfile,
            settings = AppSettings(),
            subscriptionCount = 4,
            playlistCount = 3,
            downloadCount = 12,
            isSigningIn = false,
            isGoogleConfigured = true,
            versionName = "0.5.1",
            onClose = {},
            onSignIn = {},
            onSignOut = {},
            onPickPhoto = {},
            onRenameProfile = {},
            onAudioQualityChange = {},
            onGlassEffectChange = {},
            onOpenDownloads = {}
        )
    }
}
