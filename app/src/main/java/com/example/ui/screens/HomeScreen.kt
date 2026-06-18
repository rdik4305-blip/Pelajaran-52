package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.withStyle
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.database.SolvedQuestion
import com.example.data.model.Account
import com.example.ui.viewmodel.SolverUiState
import com.example.ui.viewmodel.SolvedQuestionViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: SolvedQuestionViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeAccount by viewModel.activeAccount.collectAsStateWithLifecycle()
    val accountsList by viewModel.accountsList.collectAsStateWithLifecycle()

    if (activeAccount == null) {
        AccountSelectionScreen(
            accounts = accountsList,
            onAccountSelected = { accountId ->
                viewModel.login(accountId)
            },
            onAddAccount = { actName, actEmail, actSchool, actColorHex ->
                viewModel.createAndLoginAccount(actName, actEmail, actSchool, actColorHex)
            },
            onDeleteAccount = { accountId ->
                viewModel.deleteAccount(accountId)
            },
            onEditAccount = { updated ->
                viewModel.editAccount(updated)
            },
            getAccountPlan = { accountId ->
                viewModel.getPlanForAccount(accountId)
            },
            getAccountStreak = { accountId ->
                viewModel.getStreakForAccount(accountId)
            },
            getAccountSolvedCount = { accountId ->
                viewModel.getSolvedCountForAccount(accountId)
            }
        )
        return
    }

    val solverState by viewModel.solverState.collectAsStateWithLifecycle()
    val historyQuestions by viewModel.historyQuestions.collectAsStateWithLifecycle()
    val selectedSubject by viewModel.selectedSubject.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedImageUri by viewModel.selectedImageUri.collectAsStateWithLifecycle()
    val additionalNotes by viewModel.additionalNotes.collectAsStateWithLifecycle()

    // Subscription and limits states
    val activePlan by viewModel.activePlan.collectAsStateWithLifecycle()
    val remainingLimit by viewModel.remainingLimit.collectAsStateWithLifecycle()
    val studyStreak by viewModel.studyStreak.collectAsStateWithLifecycle()
    var showSubscriptionDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var activeFeatureTab by remember { mutableStateOf(0) }

    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(solverState) {
        if (solverState is SolverUiState.Success) {
            Toast.makeText(context, "Solusi berhasil dibuat oleh Guru AI! ✨", Toast.LENGTH_SHORT).show()
        }
    }

    // Option state for dialog picker
    var showPickerDialog by remember { mutableStateOf(false) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Helper to create temp file and get its URI for standard camera app
    fun generateCameraUri(): Uri {
        val tempFolder = File(context.cacheDir, "camera_photos")
        if (!tempFolder.exists()) tempFolder.mkdirs()
        val file = File(tempFolder, "camera_capture_${System.currentTimeMillis()}.jpg")
        file.createNewFile()
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    // Launchers
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.setSelectedImage(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success && tempCameraUri != null) {
            viewModel.setSelectedImage(tempCameraUri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    val acc = activeAccount
                    if (acc != null) {
                        val colorInt = try {
                            val parsedHex = if (acc.avatarColorHex.startsWith("#")) acc.avatarColorHex else "#3B82F6"
                            Color(android.graphics.Color.parseColor(parsedHex))
                        } catch (e: Exception) {
                            MaterialTheme.colorScheme.primary
                        }
                        val initials = acc.name.split(" ").take(2).map { it.firstOrNull() ?: "" }.joinToString("").uppercase()
                        
                        var showLogoutConfirm by remember { mutableStateOf(false) }
                        
                        Box(
                            modifier = Modifier
                                .padding(start = 12.dp, end = 4.dp)
                                .size(34.dp)
                                .background(color = colorInt, shape = CircleShape)
                                .clickable { showLogoutConfirm = true }
                                .testTag("appbar_profile_avatar"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        
                        if (showLogoutConfirm) {
                            AlertDialog(
                                onDismissRequest = { showLogoutConfirm = false },
                                title = { Text("Aktivitas Akun 👤", fontWeight = FontWeight.Bold) },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Anda saat ini masuk sebagai:", fontSize = 13.sp)
                                        Text(acc.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                                        Text(acc.email, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(acc.school, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text("Apakah Anda ingin keluar (log out) untuk berganti ke akun siswa lainnya?")
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            showLogoutConfirm = false
                                            viewModel.logout()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.testTag("logout_confirm_button")
                                    ) {
                                        Text("Keluar / Ganti Akun", fontWeight = FontWeight.Bold)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showLogoutConfirm = false }) {
                                        Text("Batal")
                                    }
                                },
                                modifier = Modifier.testTag("logout_dialog")
                            )
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = "Pelajaran",
                            modifier = Modifier.padding(end = 8.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Solusi Soal AI",
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.SansSerif
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showHelpDialog = true },
                        modifier = Modifier
                            .testTag("appbar_help_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Help,
                            contentDescription = "Pusat Bantuan & CS",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = { showSubscriptionDialog = true },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("appbar_subscription_button")
                    ) {
                        if (activePlan == "Gratis") {
                            Icon(
                                imageVector = Icons.Default.CardMembership,
                                contentDescription = "Upgrade Premium",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = "Premium Aktif",
                                tint = Color(0xFFD97706)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // Main views transition based on solver API state
            AnimatedContent(
                targetState = solverState,
                transitionSpec = {
                    fadeIn() togetherWith fadeOut()
                },
                label = "SolverStateAnimator"
            ) { state ->
                when (state) {
                    is SolverUiState.Idle, is SolverUiState.Error -> {
                        // Display home dashboard for upload/input
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // 1. Hero Banner
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.primaryContainer,
                                            RoundedCornerShape(16.dp)
                                        )
                                ) {
                                    // Use our generated study illustration asset
                                    Image(
                                        painter = painterResource(id = R.drawable.hero_study),
                                        contentDescription = "Deskripsi Ilustrasi Pelajaran",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    // Overlay grand gradient for professional title legibility
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        Color.Black.copy(alpha = 0.75f)
                                                    )
                                                )
                                            )
                                    )
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(16.dp)
                                    ) {
                                        Text(
                                            text = "Tanya PR Sekolah Instan!",
                                            color = Color.White,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Ambil foto tugas atau soal pelajaranmu, AI kami akan menganalisis & menjawab lengkap!",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }
                            }

                            // Interactive Subscription Status Card
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (activePlan != "Gratis") {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        }
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (activePlan != "Gratis") Color(0xFFD97706) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("subscription_status_card")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(
                                                    if (activePlan != "Gratis") Color(0xFFFEF3C7) else MaterialTheme.colorScheme.surface,
                                                    CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (activePlan != "Gratis") Icons.Default.WorkspacePremium else Icons.Default.CardMembership,
                                                contentDescription = null,
                                                tint = if (activePlan != "Gratis") Color(0xFFD97706) else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (activePlan != "Gratis") "Paket: $activePlan 👑" else "Paket: Gratis (Free)",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (activePlan != "Gratis") {
                                                    "Tanya Guru AI tanpa batas aktif! ✨"
                                                } else {
                                                    "Sisa kuota gratis hari ini: $remainingLimit tanya"
                                                },
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Button(
                                            onClick = { showSubscriptionDialog = true },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (activePlan != "Gratis") MaterialTheme.colorScheme.secondary else Color(0xFFD97706),
                                                contentColor = Color.White
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .height(34.dp)
                                                .testTag("upgrade_subscription_button"),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = if (activePlan != "Gratis") "Kelola" else "Tingkatkan",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            // Error prompt if previous attempt failed
                            if (state is SolverUiState.Error) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.errorContainer
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Error,
                                                contentDescription = "Error",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.padding(end = 12.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Proses Gagal",
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                                Text(
                                                    text = state.message,
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    lineHeight = 18.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Image Picker Container Frame
                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Gambar Soal Pelajaran",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )

                                    if (selectedImageUri == null) {
                                        // Dotted picker area
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(180.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                                .border(
                                                    width = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable { showPickerDialog = true }
                                                .testTag("image_picker_area"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.padding(16.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CameraEnhance,
                                                    contentDescription = "Pilih Gambar",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(48.dp)
                                                )
                                                Text(
                                                    text = "Ketuk untuk Ambil Foto / Pilih Gambar",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "Mendukung JPG, JPEG, PNG",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                )
                                            }
                                        }

                                        // Direct interactive actions buttons for quick touch triggers
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    val captureUri = generateCameraUri()
                                                    tempCameraUri = captureUri
                                                    cameraLauncher.launch(captureUri)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("direct_camera_button"),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PhotoCamera,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Buka Kamera",
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp
                                                )
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    galleryLauncher.launch("image/*")
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("direct_gallery_button"),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PhotoLibrary,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Pilih Galeri",
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    } else {
                                        // Selected preview frame
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(220.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant,
                                                    RoundedCornerShape(12.dp)
                                                )
                                        ) {
                                            AsyncImage(
                                                model = selectedImageUri,
                                                contentDescription = "Gambar Pilihan",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Fit
                                            )

                                            // Close button array to deselect
                                            IconButton(
                                                onClick = { viewModel.setSelectedImage(null) },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp)
                                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                                    .size(36.dp)
                                                    .testTag("remove_image_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Hapus Gambar",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        // Option to re-shoot or switch if already selected
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    val captureUri = generateCameraUri()
                                                    tempCameraUri = captureUri
                                                    cameraLauncher.launch(captureUri)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(40.dp)
                                                    .testTag("direct_re_camera_button"),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PhotoCamera,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Foto Ulang",
                                                    fontSize = 12.sp
                                                )
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    galleryLauncher.launch("image/*")
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(40.dp)
                                                    .testTag("direct_re_gallery_button"),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PhotoLibrary,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Ganti Gambar",
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. Subject selection pills filter context
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Fokus Mata Pelajaran",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    val listSubjects = listOf(
                                        "Semua", "Matematika", "Fisika", "Kimia", "Biologi",
                                        "Bahasa Inggris", "Sejarah", "Lainnya"
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(listSubjects) { sub ->
                                            val isSelected = selectedSubject == sub
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = { viewModel.setSelectedSubject(sub) },
                                                label = { Text(text = sub) },
                                                leadingIcon = {
                                                    if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = "Selected",
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.testTag("subject_chip_$sub")
                                            )
                                        }
                                    }
                                }
                            }

                            // 4. Notes and supplementary details input
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Tulis Soal / Catatan Tambahan (Opsional)",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    OutlinedTextField(
                                        value = additionalNotes,
                                        onValueChange = { viewModel.setAdditionalNotes(it) },
                                        placeholder = {
                                            Text(
                                                "Ketik soal Anda di sini jika tidak menggunakan gambar atau tambahkan catatan khusus...",
                                                fontSize = 14.sp
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 100.dp)
                                            .testTag("additional_notes_input"),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() })
                                    )
                                }
                            }

                            // 5. Submit Action Button
                            item {
                                Button(
                                    onClick = {
                                        keyboardController?.hide()
                                        viewModel.solveQuestion(
                                            if (selectedSubject == "Semua") "Lainnya" else selectedSubject
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                        .height(52.dp)
                                        .testTag("solve_problem_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Psychology,
                                        contentDescription = null,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    Text(
                                        text = "Tanyakan ke Guru AI! ⚡",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                            }

                            // CUSTOM INTERACTIVE FEATURES & SOCIAL CHAT CORNER
                            item {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Fitur Belajar Pintar 🚀",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("interactive_features_card"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        // Dynamic responsive tabs row
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(
                                                "🎯 Target" to 0,
                                                "🏆 Juara AI" to 1,
                                                "📚 Rumus" to 2
                                            ).forEach { (label, index) ->
                                                val isSelected = activeFeatureTab == index
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                                                        )
                                                        .clickable { activeFeatureTab = index }
                                                        .padding(vertical = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = label,
                                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(14.dp))

                                        // Dynamic Active Panel content based on tab
                                        when (activeFeatureTab) {
                                            0 -> {
                                                // TAB 0: STREAK & FOCUS PROGRESS
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column {
                                                            Text(
                                                                text = "Streak Belajar Aktif",
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 13.sp,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                            Text(
                                                                text = "$studyStreak Hari Beruntun! 🔥",
                                                                fontWeight = FontWeight.ExtraBold,
                                                                fontSize = 20.sp,
                                                                color = Color(0xFFD97706)
                                                            )
                                                        }
                                                        Button(
                                                            onClick = {
                                                                viewModel.triggerManualCheckIn()
                                                                Toast.makeText(context, "Absen harian tercatat! Streak bertambah! 🎯🔥", Toast.LENGTH_SHORT).show()
                                                            },
                                                            colors = ButtonDefaults.buttonColors(
                                                                containerColor = Color(0xFF10B981)
                                                            ),
                                                            shape = RoundedCornerShape(8.dp),
                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                            modifier = Modifier.height(34.dp)
                                                        ) {
                                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("Presensi", fontSize = 11.sp, color = Color.White)
                                                        }
                                                    }

                                                    LinearProgressIndicator(
                                                        progress = { (studyStreak % 7).toFloat() / 7f + 0.1f },
                                                        color = Color(0xFFD97706),
                                                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(8.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                    )

                                                    Text(
                                                        text = "Tips hari ini: Kerjakan minimal 1 soal setiap hari agar streak tidak patah, ingatan tetap tajam! 🧠",
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        lineHeight = 15.sp,
                                                        modifier = Modifier.padding(top = 4.dp)
                                                    )
                                                }
                                            }
                                            1 -> {
                                                // TAB 1: STUDI LEADERBOARD (JUARA AI)
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(
                                                        text = "Papan Peringkat Belajar Nasional 🇮🇩",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.sp,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    
                                                    val meName = activeAccount?.let { "👤 ${it.name} (Kamu)" } ?: "👤 Kamu (Siswa AI)"
                                                    val meSchool = activeAccount?.school ?: "Pecinta Ilmu"
                                                    val rankUserCount = historyQuestions.size + 15
                                                    val mockLeaderboard = listOf(
                                                        Triple("🥇 Nabila Azzahra", "SMA N 3 Yogyakarta", "148 Soal"),
                                                        Triple("🥈 Doni Setiawan", "SMP N 5 Surabaya", "122 Soal"),
                                                        Triple("🥉 Clara Melati", "SMA N 1 Jakarta", "105 Soal"),
                                                        Triple(meName, meSchool, "$rankUserCount Soal")
                                                    )

                                                    mockLeaderboard.forEach { (name, school, count) ->
                                                        val isMe = name.contains("Kamu") || (activeAccount != null && name.contains(activeAccount!!.name))
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .background(
                                                                    if (isMe) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent,
                                                                    RoundedCornerShape(6.dp)
                                                                )
                                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column {
                                                                Text(
                                                                    text = name,
                                                                    fontWeight = if (isMe) FontWeight.Bold else FontWeight.Medium,
                                                                    fontSize = 12.sp,
                                                                    color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                                )
                                                                Text(text = school, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                            }
                                                            Text(text = count, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                                                        }
                                                    }
                                                }
                                            }
                                            2 -> {
                                                // TAB 2: QUICK STUDY EQUATION CHEAT SHEETS
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Text(
                                                        text = "Rumus Sekolah Populer (Salin Cepat 📋)",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.sp,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )

                                                    val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    val formulas = listOf(
                                                        "Matematika (Fungsi Kuadrat)" to "x = (-b ± √(b² - 4ac)) / 2a",
                                                        "Fisika (Gaya Newton)" to "F = m * a",
                                                        "Kimia (Hukum Gas Ideal)" to "P * V = n * R * T"
                                                    )

                                                    formulas.forEach { (title, formula) ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                                                .clickable {
                                                                    val clip = ClipData.newPlainText("Rumus", formula)
                                                                    clipboardManager.setPrimaryClip(clip)
                                                                    Toast.makeText(context, "$title disalin ke papan klip!", Toast.LENGTH_SHORT).show()
                                                                }
                                                                .padding(8.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(text = title, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                                                                Text(text = formula, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary, fontFamily = FontFamily.Monospace)
                                                            }
                                                            Icon(Icons.Default.ContentCopy, contentDescription = "Salin", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // TESTIMONIAL FEEDBACK PANEL
                            item {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Ulasan & Feedback Sukses 💬",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                                Text(
                                    text = "Apa kata mereka yang sudah mencoba aplikasi ini?",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val testimonials = listOf(
                                        Triple("Budi Santoso", "Siswa SMA Jakarta", "Sangat membantu buat ngerjain tugas matematika tersulit! Penjelasannya gampang dipahami, runut langkah-demi-langkah. Mantap ⭐⭐⭐⭐⭐"),
                                        Triple("Ibu Siti Aminah", "Orang Tua Murid", "Sekarang saya bisa bantu membimbing anak belajar PR Fisika di rumah tanpa bingung lagi. Guru AI ini sangat pintar! ⭐⭐⭐⭐⭐"),
                                        Triple("Rian Hidayat", "SMP 2 Bandung", "Keren banget! Tulisan tangan saya di kertas buram yang agak berantakan saja masih bisa dibaca oleh sistem. Sangat rekomen! ⭐⭐⭐⭐⭐"),
                                        Triple("Kak Dewi Lestari", "Mahasiswi Kimia UI", "Solusinya sangat komprehensif, tidak hanya memberikan hasil akhir tapi juga menjabarkan rumus dan konsep intinya. Juara! ⭐⭐⭐⭐⭐"),
                                        Triple("Ahmad Fauzi", "Siswa SMK Malang", "Tertolong sekali dengan limits gratis 3 soal per harinya. Setelah merasa cocok, saya langsung upgrade bulanan supaya bebas nanya tugas! ⭐⭐⭐⭐⭐")
                                    )

                                    items(testimonials) { (name, info, review) ->
                                        Card(
                                            modifier = Modifier
                                                .width(260.dp)
                                                .height(145.dp)
                                                .testTag("testimonial_${name.replace(" ", "_").lowercase()}"),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surface
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(12.dp),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    // Beautiful custom circular avatar
                                                    Box(
                                                        modifier = Modifier
                                                            .size(32.dp)
                                                            .background(
                                                                MaterialTheme.colorScheme.primaryContainer,
                                                                CircleShape
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        val initials = if (name.length >= 2) name.take(2).uppercase() else name.take(1).uppercase()
                                                        Text(
                                                            text = initials,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.sp
                                                        )
                                                    }

                                                    Column {
                                                        Text(text = name, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                                        Text(text = info, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }

                                                Text(
                                                    text = review,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 4,
                                                    overflow = TextOverflow.Ellipsis,
                                                    lineHeight = 14.sp,
                                                    modifier = Modifier.weight(1f).padding(top = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 6. History List Header
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Riwayat Pembahasan Soal",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (historyQuestions.isNotEmpty()) {
                                        Text(
                                            text = "${historyQuestions.size} Solusi",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                            }

                            // Search bar for History
                            item {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { viewModel.setSearchQuery(it) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = "Search"
                                        )
                                    },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                                Icon(
                                                    imageVector = Icons.Default.Clear,
                                                    contentDescription = "Clear"
                                                )
                                            }
                                        }
                                    },
                                    placeholder = { Text("Cari riwayat pertanyaan/solusi...") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("history_search_input"),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                                )
                            }

                            // History Items Grid/List
                            if (historyQuestions.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.FolderOpen,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                                modifier = Modifier.size(56.dp)
                                            )
                                            Text(
                                                text = "Belum Ada Riwayat Kerja",
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                            Text(
                                                text = "Selesaikan soal tugas harianmu sekarang untuk menyimpannya di sini.",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.outline,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(horizontal = 24.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(historyQuestions) { question ->
                                    HistoryQuestionCard(
                                        question = question,
                                        onClick = { viewModel.viewSolvedQuestionDetail(question) },
                                        onDelete = { viewModel.deleteHistoryItem(question) }
                                    )
                                }
                            }

                            // Spacing bar at bottom
                            item { Spacer(modifier = Modifier.height(40.dp)) }
                        }
                    }

                    is SolverUiState.Loading -> {
                        // High-fidelity structured skeleton and loading screen
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            // Part A: Status Header with dynamic progress messages
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.size(54.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(50.dp),
                                                strokeWidth = 4.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.primaryContainer
                                            )
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = "Analisis AI",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Guru AI Sedang Memikirkan Jawaban... 🧠",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            
                                            // Continuous funny updates to satisfy the user wait screen
                                            var progressText by remember { mutableStateOf("Membaca teks dari gambar...") }
                                            LaunchedEffect(Unit) {
                                                val phases = listOf(
                                                    "Membaca teks & mendeteksi soal pelajaran...",
                                                    "Menganalisis rumus & konsep mata pelajaran...",
                                                    "AI sedang menyusun pembahasan langkah-demi-langkah...",
                                                    "Mematangkan keakuratan solusi soal sekolah...",
                                                    "Hampir selesai! Merapikan hasil jawaban..."
                                                )
                                                var index = 0
                                                while (true) {
                                                    kotlinx.coroutines.delay(2800)
                                                    index = (index + 1) % phases.size
                                                    progressText = phases[index]
                                                }
                                            }
                                            
                                            Text(
                                                text = progressText,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.secondary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            // Part B: High-Fidelity Bone/Skeleton Document screen mimicking the layout structure of a SolvedQuestion success state
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                userScrollEnabled = false // Keep fixed preview look
                            ) {
                                // Subject Tag mimic
                                item {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        PulseLoadingBox(
                                            modifier = Modifier
                                                .width(100.dp)
                                                .height(28.dp),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        PulseLoadingBox(
                                            modifier = Modifier
                                                .width(140.dp)
                                                .height(20.dp),
                                            shape = RoundedCornerShape(4.dp)
                                        )
                                    }
                                }

                                // Image card placeholder skeleton
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PulseLoadingBox(
                                            modifier = Modifier.fillMaxSize(),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Image,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                            modifier = Modifier.size(48.dp)
                                        )
                                    }
                                }

                                // Detected Question skeleton box
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.ChatBubbleOutline,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Mendeteksi Soal Dari Gambar...",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                                )
                                            }
                                            PulseLoadingBox(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(16.dp)
                                            )
                                            PulseLoadingBox(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.85f)
                                                    .height(16.dp)
                                            )
                                        }
                                    }
                                }

                                // Solution steps section title
                                item {
                                    Text(
                                        text = "Pembahasan Guru AI",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }

                                // Lines and blocks representing a step-by-step markdown analysis
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        border = CardDefaults.outlinedCardBorder(),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            // Step 1 title
                                            PulseLoadingBox(
                                                modifier = Modifier
                                                    .width(130.dp)
                                                    .height(18.dp)
                                            )
                                            PulseLoadingBox(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.95f)
                                                    .height(12.dp)
                                            )
                                            PulseLoadingBox(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.9f)
                                                    .height(12.dp)
                                            )
                                            PulseLoadingBox(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.75f)
                                                    .height(12.dp)
                                            )

                                            Spacer(modifier = Modifier.height(4.dp))

                                            // Step 2 title
                                            PulseLoadingBox(
                                                modifier = Modifier
                                                    .width(100.dp)
                                                    .height(18.dp)
                                            )
                                            PulseLoadingBox(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.92f)
                                                    .height(12.dp)
                                            )
                                            PulseLoadingBox(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.88f)
                                                    .height(12.dp)
                                            )
                                        }
                                    }
                                }

                                // Golden response skeleton
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = Color(0xFFFFFBEB).copy(alpha = 0.5f)
                                        ),
                                        border = borderGold(),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Celebration,
                                                    contentDescription = null,
                                                    tint = Color(0xFFD97706).copy(alpha = 0.6f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Kesimpulan / Jawaban Akhir",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = Color(0xFFB45309).copy(alpha = 0.7f)
                                                )
                                            }
                                            PulseLoadingBox(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.5f)
                                                    .height(22.dp),
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is SolverUiState.Success -> {
                        // Full solution detail visual layout
                        val solved = state.solvedQuestion
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            // Sub top bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .padding(vertical = 8.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.clearActiveState() },
                                    modifier = Modifier.testTag("nav_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Kembali ke Beranda"
                                    )
                                }
                                Text(
                                    text = "Detail Pembahasan Soal",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        copyToClipboard(context, solved.explanation)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Salin solusi"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        shareSolution(context, solved.explanation)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Bagikan"
                                    )
                                }
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Subject badge card
                                item {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val colorSubject = getSubjectColor(solved.subject)
                                        Box(
                                            modifier = Modifier
                                                .background(colorSubject.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                                .border(1.dp, colorSubject, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = solved.subject,
                                                color = colorSubject,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                        }

                                        val formattedDate = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
                                            .format(Date(solved.timestamp))
                                        Text(
                                            text = formattedDate,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }

                                // Analyzed image card
                                solved.imagePath?.let { imagePath ->
                                    item {
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 240.dp),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            AsyncImage(
                                                model = File(imagePath),
                                                contentDescription = "Soal Gambar Analisis",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Fit,
                                                error = painterResource(id = R.drawable.hero_study)
                                            )
                                        }
                                    }
                                }

                                // Detected Question box
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.ChatBubbleOutline,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Pertanyaan Terdeteksi / Catatan",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = solved.questionText ?: "Pertanyaan dari gambar",
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                // Markdown Explanation
                                item {
                                    Text(
                                        text = "Pembahasan Guru AI",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }

                                // Formatted Solution lines
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        border = CardDefaults.outlinedCardBorder(),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            MarkdownSolutionText(text = solved.explanation)
                                        }
                                    }
                                }

                                // Golden framed Final Answer
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = Color(0xFFFFFBEB) // Soft warm gold
                                        ),
                                        border = borderGold(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Celebration,
                                                    contentDescription = null,
                                                    tint = Color(0xFFD97706) // Rich Amber
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Kesimpulan / Jawaban Akhir",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = Color(0xFFB45309)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = solved.finalAnswer,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1E293B)
                                            )
                                        }
                                    }
                                }

                                // Quick back buttons
                                item {
                                    Button(
                                        onClick = { viewModel.clearActiveState() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                        Text(text = "Tanyakan Soal Lain")
                                    }
                                }

                                item { Spacer(modifier = Modifier.height(32.dp)) }
                            }
                        }
                    }
                }
            }

            // Image picker bottom option sheet
            if (showPickerDialog) {
                AlertDialog(
                    onDismissRequest = { showPickerDialog = false },
                    title = {
                        Text(
                            text = "Pilih Sumber Gambar",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    },
                    text = {
                        Text("Silakan pilih apakah ingin mengambil gambar menggunakan kamera HP atau memilih dari galeri.")
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showPickerDialog = false
                                val captureUri = generateCameraUri()
                                tempCameraUri = captureUri
                                cameraLauncher.launch(captureUri)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kamera")
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showPickerDialog = false
                                galleryLauncher.launch("image/*")
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Galeri")
                            }
                        }
                    }
                )
            }

            // Subscription Modal Dialog
            if (showSubscriptionDialog) {
                SubscriptionDialog(
                    currentPlan = activePlan,
                    onPlanSelected = { selected ->
                        viewModel.selectPlan(selected)
                        val msg = if (selected == "Gratis") {
                            "Berhasil kembali ke Paket Gratis. Batas 3 pertanyaan dipulihkan."
                        } else {
                            "Berhasil mengaktifkan $selected! Nikmati akses Guru AI tanpa batas. 👑✨"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    },
                    onDismissRequest = { showSubscriptionDialog = false }
                )
            }

            // Customer Service and Help Center Dialog
            if (showHelpDialog) {
                HelpDialog(
                    onDismissRequest = { showHelpDialog = false }
                )
            }
        }
    }
}

// History individual card widget
@Composable
fun HistoryQuestionCard(
    question: SolvedQuestion,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onClick() }
            .testTag("history_card_${question.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Visual local image thumbnail Copied from physical files copy uri
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (question.imagePath != null) {
                    AsyncImage(
                        model = File(question.imagePath),
                        contentDescription = "Thumb",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = R.drawable.hero_study)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(28.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val subjectColor = getSubjectColor(question.subject)
                    Box(
                        modifier = Modifier
                            .background(subjectColor.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                            .border(0.5.dp, subjectColor, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = question.subject,
                            color = subjectColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val dateStr = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                        .format(Date(question.timestamp))
                    Text(
                        text = dateStr,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = question.questionText ?: "Pertanyaan dari gambar",
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Jawaban: ${question.finalAnswer}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Remove button for simple task deletion
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_history_button_${question.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Hapus Riwayat",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// Basic custom markdown helper to formatting Gemini output comfortably for reader comprehension
@Composable
fun MarkdownSolutionText(text: String) {
    val cleanSource = text
        .replace("\\[JAWABAN AKHIR: (.*?)\\]".toRegex(), "")
        .replace("MATA PELAJARAN: (.*?)\n".toRegex(), "")
        .replace("PERTANYAAN: (.*?)\n".toRegex(), "")
        .trim()

    val paragraphs = cleanSource.split("\n")
    paragraphs.forEach { paragraph ->
        if (paragraph.trim().startsWith("-") || paragraph.trim().startsWith("*")) {
            // Unordered list item
            val itemText = paragraph.replaceFirst("[-*]".toRegex(), "").trim()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = "•",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp),
                    fontSize = 14.sp
                )
                Text(
                    text = formatBoldText(itemText),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        } else if (paragraph.trim().matches("^[0-9]+\\.(.*)".toRegex())) {
            // Ordered list item
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = paragraph.takeWhile { it != '.' } + ".",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp),
                    fontSize = 14.sp
                )
                val itemText = paragraph.dropWhile { it != '.' }.drop(1).trim()
                Text(
                    text = formatBoldText(itemText),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        } else if (paragraph.trim().startsWith("#")) {
            // Subtitle header
            val headerText = paragraph.replace("#".toRegex(), "").trim()
            Text(
                text = headerText,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        } else if (paragraph.trim().isNotEmpty()) {
            // Standard body paragraph
            Text(
                text = formatBoldText(paragraph.trim()),
                fontSize = 14.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

// Simple text formatter to apply bold style to any **text** occurrences nicely inside compose
@Composable
fun formatBoldText(source: String): androidx.compose.ui.text.AnnotatedString {
    return androidx.compose.ui.text.buildAnnotatedString {
        val parts = source.split("**")
        parts.forEachIndexed { index, part ->
            if (index % 2 == 1) {
                withStyle(style = androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                    append(part)
                }
            } else {
                append(part)
            }
        }
    }
}

// Gold Framed Border helper
@Composable
fun borderGold() = CardDefaults.outlinedCardBorder().copy(
    width = 1.5.dp,
    brush = Brush.horizontalGradient(listOf(Color(0xFFF59E0B), Color(0xFFD97706)))
)

// Subject categories colorful badge
fun getSubjectColor(subject: String): Color {
    return when (subject.lowercase().trim()) {
        "matematika" -> Color(0xFF0284C7)     // Light Blue
        "fisika" -> Color(0xFFDC2626)          // Terracotta Red
        "kimia" -> Color(0xFF7C3AED)           // Purple
        "biologi" -> Color(0xFF059669)         // Emerald Green
        "bahasa inggris" -> Color(0xFF4F46E5)   // Indigo Blue
        "sejarah" -> Color(0xFFD97706)         // Amber Orange
        else -> Color(0xFF475569)              // Slate Grey
    }
}

// Clipboard copying utility
fun copyToClipboard(context: Context, text: String) {
    try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Solusi Soal AI", text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Selesai disalin ke papan klip!", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Gagal menyalin teks.", Toast.LENGTH_SHORT).show()
    }
}

// Sheet sharing utility
fun shareSolution(context: Context, text: String) {
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Solusi Soal Pelajaran - PR")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan via..."))
    } catch (e: Exception) {
        Toast.makeText(context, "Gagal membagikan pembahasan.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun PulseLoadingBox(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp)
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = alpha * 0.12f))
    )
}

@Composable
fun SubscriptionDialog(
    currentPlan: String,
    onPlanSelected: (String) -> Unit,
    onDismissRequest: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = Color(0xFFD97706),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Langganan Premium 👑",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Dapatkan solusi tanpa batas, analisis super cepat & pembahasan mendalam terperinci.",
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                // Tier 1: Gratis
                item {
                    SubscriptionTierItem(
                        title = "Paket Gratis (Free)",
                        price = "Rp 0 / Selamanya",
                        description = "3 pertanyaan per hari • Fitur standar harian",
                        features = listOf("3 Solusi soal per hari", "Penjelasan standar", "Didukung iklan"),
                        isSelected = currentPlan == "Gratis",
                        isPopular = false,
                        onClick = {
                            onPlanSelected("Gratis")
                            onDismissRequest()
                        }
                    )
                }

                // Tier 2: Premium Mingguan (Cheapest)
                item {
                    SubscriptionTierItem(
                        title = "Premium Mingguan",
                        price = "Rp 5.000 / Minggu",
                        description = "Sangat murah! Cocok untuk persiapan ujian dadakan",
                        features = listOf("Pertanyaan Tanpa Batas ⚡", "Pembahasan Konsep & Rumus 👁️‍🗨️", "Bebas Iklan Pengganggu", "Aktif Selama 7 Hari Penuntasan"),
                        isSelected = currentPlan == "Premium Mingguan",
                        isPopular = true,
                        popularLabel = "Paling Murah! 🔥",
                        onClick = {
                            onPlanSelected("Premium Mingguan")
                            onDismissRequest()
                        }
                    )
                }

                // Tier 3: Premium Bulanan
                item {
                    SubscriptionTierItem(
                        title = "Premium Bulanan",
                        price = "Rp 29.000 / Month",
                        description = "Solusi tanpa batas • Sangat Fleksibel",
                        features = listOf("Pertanyaan Tanpa Batas ⚡", "Pembahasan Mendalam & Akurat 🧠", "Bebas Iklan", "Dukungan Prioritas CS"),
                        isSelected = currentPlan == "Premium Bulanan",
                        isPopular = true,
                        popularLabel = "Paling Populer",
                        onClick = {
                            onPlanSelected("Premium Bulanan")
                            onDismissRequest()
                        }
                    )
                }

                // Tier 4: Premium Semesteran (Medium High)
                item {
                    SubscriptionTierItem(
                        title = "Premium Semesteran",
                        price = "Rp 119.000 / 6 Bulan",
                        description = "Hemat 30%! Cocok untuk 1 Semester penuh",
                        features = listOf("Semua Keuntungan Bulanan", "Hemat Lebih Dekat 30% 💥", "Simpan PDF Pembahasan", "Teman UTS & UAS Terpercaya"),
                        isSelected = currentPlan == "Premium Semesteran",
                        isPopular = true,
                        popularLabel = "Hemat 30%",
                        onClick = {
                            onPlanSelected("Premium Semesteran")
                            onDismissRequest()
                        }
                    )
                }

                // Tier 5: Premium Tahunan (Highest/Best value)
                item {
                    SubscriptionTierItem(
                        title = "Premium Tahunan",
                        price = "Rp 199.000 / Tahun",
                        description = "Sangat hemat! Hanya Rp 16.500 / bulan",
                        features = listOf("Semua Keuntungan Bulanan", "Hemat Lebih dari 40% 🔥", "Simpan & Ekspor PDF Pembahasan", "Dukungan Prioritas Utama (VIP)"),
                        isSelected = currentPlan == "Premium Tahunan",
                        isPopular = true,
                        popularLabel = "Hemat 40%!",
                        isGolden = true,
                        onClick = {
                            onPlanSelected("Premium Tahunan")
                            onDismissRequest()
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismissRequest,
                modifier = Modifier.testTag("close_subscription_dialog_button")
            ) {
                Text("Tutup", fontWeight = FontWeight.Bold)
            }
        },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("subscription_dialog")
    )
}

@Composable
fun SubscriptionTierItem(
    title: String,
    price: String,
    description: String,
    features: List<String>,
    isSelected: Boolean,
    isPopular: Boolean,
    popularLabel: String = "",
    isGolden: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                if (isGolden) Color(0xFFFEF3C7).copy(alpha = 0.5f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            2.dp,
            if (isSelected) {
                if (isGolden) Color(0xFFD97706) else MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("tier_${title.replace(" ", "_").lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (isGolden) Color(0xFF92400E) else MaterialTheme.colorScheme.onSurface
                )
                if (isPopular) {
                    Box(
                        modifier = Modifier
                            .background(
                                if (isGolden) Color(0xFFF59E0B) else MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = popularLabel,
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Text(
                text = price,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = if (isGolden) Color(0xFFB45309) else MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                text = description,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )

            HorizontalDivider(
                color = DividerDefaults.color.copy(alpha = 0.4f),
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // Features list Checkmarks
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                features.forEach { feature ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Fitur",
                            tint = if (isGolden) Color(0xFFD97706) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = feature,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HelpDialog(
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(0) } // 0: Tanya Jawab (FAQ), 1: Hubungi CS (Direct / Form)
    
    // For Form submission
    var supportCategory by remember { mutableStateOf("Bug") }
    var supportMessage by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var showSubmissionSuccess by remember { mutableStateOf(false) }
    var generatedTicketId by remember { mutableStateOf("") }
    
    // Expandable states for FAQ items
    var expandedFaqIndex by remember { mutableStateOf(-1) }
    
    val faqList = listOf(
        "Bagaimana cara kerja Solusi Soal AI?" to "Cukup ambil foto soal ujian atau lembar kerja/PR kamu, lalu ketuk 'Minta Solusi Guru AI'. AI kami akan menganalisis tulisan tangan/teks cetak untuk mendeteksi soal dan menjabarkan langkah pembahasan konsep & rumus secara detail.",
        "Mengapa kuota gratis saya terbatas?" to "Akun gratis memiliki jatah harian sebanyak 3 pertanyaan guna menyeimbangkan performa server bagi semua pengguna secara adil. Anda dapat melanggan Premium untuk mengajukan pertanyaan tak terbatas.",
        "Bagaimana jika aplikasi gagal membaca gambar?" to "Pastikan kondisi pencahayaan cukup terang, hindari bayangan tebal, letakkan kertas rata, dan pastikan tulisan tangan atau teks terbaca jelas dalam batas fokus frame kamera.",
        "Apakah langganan Premium bisa dibatalkan harian?" to "Langganan Premium bersifat bulanan atau tahunan dan sangat fleksibel. Anda dapat mengelola paket pendaftaran Anda kapan saja melalui modal Kelola Layanan Pelanggan.",
        "Mata pelajaran apa saja yang didukung?" to "Sistem Guru AI kami mendukung secara optimal pelajaran Matematika, Fisika, Kimia, Biologi, Bahasa Indonesia, Bahasa Inggris, Ilmu Pengetahuan Alam (IPA), dan Ilmu Pengetahuan Sosial (IPS)."
    )

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.QuestionAnswer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pusat Bantuan & CS 💬",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Layanan pelanggan siap membantu menyelesaikan kendala & menjawab pertanyaan Anda.",
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 14.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Tab selectors inside Dialog to maximize space without cluttering the screen!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Tanya Jawab (FAQ)", "Hubungi CS").forEachIndexed { index, title ->
                        val isSelected = activeTab == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                                .clickable { activeTab = index }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                if (showSubmissionSuccess) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Laporan Terkirim! 🎉",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tiket Anda: $generatedTicketId",
                            color = MaterialTheme.colorScheme.secondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tim Customer Service kami akan meninjau laporan Anda dan menghubungi kembali via email atau chat terdaftar secepatnya. Terima kasih atas masukan Anda!",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            lineHeight = 14.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(
                            onClick = { 
                                showSubmissionSuccess = false
                                supportMessage = ""
                            }
                        ) {
                            Text("Kirim Laporan Baru", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                } else {
                    when (activeTab) {
                        0 -> {
                            // TAB 0: FAQ List
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                            ) {
                                items(faqList.size) { index ->
                                    val (question, answer) = faqList[index]
                                    val isExpanded = expandedFaqIndex == index
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                expandedFaqIndex = if (isExpanded) -1 else index
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = question,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            if (isExpanded) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(vertical = 6.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                                )
                                                Text(
                                                    text = answer,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    lineHeight = 14.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        1 -> {
                            // TAB 1: CONTACT FORM / SOCIAL LINK TRIGGERS
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Hubungi Langsung Lewat Medsos 💬",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // WhatsApp CS
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFFDCF8C6)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                try {
                                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                                        data = Uri.parse("https://wa.me/6281234567890?text=Halo%20Admin%20Guru%20AI%20Solusi%20Soal%2C%20saya%20butuh%20bantuan%20mengenai%20aplikasi.")
                                                    }
                                                    context.startActivity(intent)
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, "Tidak bisa membuka browser/WhatsApp", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.Chat, contentDescription = null, tint = Color(0xFF075E54), modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("WhatsApp", color = Color(0xFF075E54), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        }
                                    }

                                    // Email CS
                                    Card(
                                        colors = CardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            disabledContainerColor = Color.Transparent,
                                            disabledContentColor = Color.Transparent
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                try {
                                                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                                                        data = Uri.parse("mailto:support@solusisoalai.com")
                                                        putExtra(Intent.EXTRA_SUBJECT, "Layanan Bantuan Aplikasi Solusi Soal AI")
                                                        putExtra(Intent.EXTRA_TEXT, "Halo Support,\n\nSaya menggunakan aplikasi Solusi Soal AI dan mengalami masalah: ")
                                                    }
                                                    context.startActivity(intent)
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, "Tidak bisa menghubungi email", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Kirim Email", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        }
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                                Text(
                                    text = "Formulir Layanan Tiket Pengaduan 📝",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                // Category selection row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("Bug", "Bayar", "Saran").forEach { cat ->
                                        val isCatSelected = supportCategory == cat
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (isCatSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isCatSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .clickable { supportCategory = cat }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = cat,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isCatSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                // Message input field
                                OutlinedTextField(
                                    value = supportMessage,
                                    onValueChange = { supportMessage = it },
                                    label = { Text("Jelaskan keluhan/pertanyaan Anda", fontSize = 10.sp) },
                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 10.sp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(80.dp)
                                        .testTag("support_message_input"),
                                    maxLines = 4,
                                    enabled = !isSubmitting
                                )

                                // Submit Button
                                Button(
                                    onClick = {
                                        if (supportMessage.trim().isEmpty()) {
                                            Toast.makeText(context, "Silakan isi pesan Anda terlebih dahulu.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            isSubmitting = true
                                            // Simulate server submission processing
                                            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                                isSubmitting = false
                                                generatedTicketId = "TKT-${System.currentTimeMillis().toString().takeLast(6)}"
                                                showSubmissionSuccess = true
                                                Toast.makeText(context, "Laporan Terkirim!", Toast.LENGTH_SHORT).show()
                                            }, 1200)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .testTag("submit_support_ticket_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(8.dp),
                                    enabled = !isSubmitting
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Kirim Laporan Tiket", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismissRequest,
                modifier = Modifier.testTag("close_help_dialog_button")
            ) {
                Text("Selesai", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("help_center_dialog")
    )
}

@Composable
fun AccountSelectionScreen(
    accounts: List<Account>,
    onAccountSelected: (String) -> Unit,
    onAddAccount: (name: String, email: String, school: String, colorHex: String) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onEditAccount: (Account) -> Unit,
    getAccountPlan: (String) -> String,
    getAccountStreak: (String) -> Int,
    getAccountSolvedCount: (String) -> Int
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    
    // Edit/Delete target account reference
    var selectedAccountToEdit by remember { mutableStateOf<Account?>(null) }
    var selectedAccountToDelete by remember { mutableStateOf<Account?>(null) }
    
    // Add account fields
    var selectedColorHex by remember { mutableStateOf("#3B82F6") } // default
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var school by remember { mutableStateOf("") }
    
    // Edit account fields
    var editName by remember { mutableStateOf("") }
    var editEmail by remember { mutableStateOf("") }
    var editSchool by remember { mutableStateOf("") }
    var editAvatarColorHex by remember { mutableStateOf("#3B82F6") }
    
    // Search & Filter state
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua") } // Semua, SD, SMP, SMA, Kuliah/Umum
    
    val colors = listOf("#3B82F6", "#10B981", "#EC4899", "#8B5CF6", "#F59E0B", "#EF4444")
    val categories = listOf("Semua", "SD 🏫", "SMP 📝", "SMA ⚡", "Kuliah/Umum 🎓")
    
    // Helper to check school match
    fun isSchoolCategoryMatched(schoolValue: String, category: String): Boolean {
        if (category == "Semua") return true
        val cleanValue = schoolValue.lowercase()
        return when {
            category.contains("SD") -> cleanValue.contains("sd") || cleanValue.contains("sekolah dasar")
            category.contains("SMP") -> cleanValue.contains("smp") || cleanValue.contains("mts") || cleanValue.contains("smk")
            category.contains("SMA") -> cleanValue.contains("sma") || cleanValue.contains("ma ") || cleanValue.contains("smk") || cleanValue.contains("smu")
            category.contains("Kuliah") -> cleanValue.contains("univ") || cleanValue.contains("unpar") || cleanValue.contains("insti") || cleanValue.contains("mahasiswa") || cleanValue.contains("kuliah") || cleanValue.contains("umum")
            else -> false
        }
    }
    
    // Filtered accounts list
    val filteredAccounts = accounts.filter { account ->
        val matchesSearch = account.name.contains(searchQuery, ignoreCase = true) || 
                            account.school.contains(searchQuery, ignoreCase = true) || 
                            account.email.contains(searchQuery, ignoreCase = true)
        val matchesCategory = isSchoolCategoryMatched(account.school, selectedCategory)
        matchesSearch && matchesCategory
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            
            // Premium Title & Badge Header
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.surfaceVariant
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
            }
            
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Aktivasi Akun Guru AI 🏫",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pilih akun siswa, perbarui biodata, atau beli langganan untuk menikmati jawaban & pembahasan lengkap Guru AI.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
            }
            
            // Search Bar & Filter Chips
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Search Input
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari berdasarkan nama atau sekolah...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_search_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    
                    // Filter Chips Horizontally
                    Text(
                        text = "Filter Jenjang Pendidikan",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(categories) { category ->
                            val isSelected = selectedCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = category },
                                label = { Text(category, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                                modifier = Modifier.testTag("filter_chip_$category"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }
            
            // Accounts List Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profil Siswa Tercatat (${filteredAccounts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    
                    if (filteredAccounts.size < accounts.size) {
                        TextButton(
                            onClick = {
                                searchQuery = ""
                                selectedCategory = "Semua"
                            }
                        ) {
                            Text("Reset Filter", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                
                if (filteredAccounts.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
                            Text("Tidak Ada Akun Ditemukan", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "Periksa kata kunci Anda atau coba buat akun baru di bawah.",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                
                filteredAccounts.forEach { account ->
                    val colorInt = try {
                        Color(android.graphics.Color.parseColor(account.avatarColorHex))
                    } catch (e: Exception) {
                        MaterialTheme.colorScheme.secondary
                    }
                    val initials = account.name.split(" ").take(2).map { it.firstOrNull() ?: "" }.joinToString("").uppercase()
                    
                    // Fetch live stats
                    val plan = getAccountPlan(account.id)
                    val streak = getAccountStreak(account.id)
                    val solvedCount = getAccountSolvedCount(account.id)
                    
                    Card(
                        onClick = { onAccountSelected(account.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_card_${account.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.5.dp, colorInt.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Avatar Icon circle
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .background(color = colorInt, shape = CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = initials,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                
                                // User Info
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = account.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        
                                        // Level category tag
                                        val levelTag = when {
                                            account.school.lowercase().contains("sd ") || account.school.lowercase().contains("sekolah dasar") -> "SD 🏫"
                                            account.school.lowercase().contains("smp") || account.school.lowercase().contains("mts") -> "SMP 📝"
                                            account.school.lowercase().contains("sma") || account.school.lowercase().contains("ma ") || account.school.lowercase().contains("smk") -> "SMA ⚡"
                                            else -> "Umum 🎓"
                                        }
                                        val levelColor = when (levelTag) {
                                            "SD 🏫" -> Color(0xFFF59E0B)
                                            "SMP 📝" -> Color(0xFF10B981)
                                            "SMA ⚡" -> Color(0xFF3B82F6)
                                            else -> Color(0xFF8B5CF6)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .background(levelColor.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(levelTag, color = levelColor, fontWeight = FontWeight.Black, fontSize = 9.sp)
                                        }
                                    }
                                    
                                    Text(
                                        text = account.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Place,
                                            contentDescription = null,
                                            tint = colorInt,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = account.school,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorInt,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                
                                // Operations (Edit & Delete buttons)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            selectedAccountToEdit = account
                                            editName = account.name
                                            editEmail = account.email
                                            editSchool = account.school
                                            editAvatarColorHex = account.avatarColorHex
                                            showEditDialog = true
                                        },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("edit_account_btn_${account.id}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Akun", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                    
                                    IconButton(
                                        onClick = {
                                            selectedAccountToDelete = account
                                            showDeleteConfirmDialog = true
                                        },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("delete_account_btn_${account.id}")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus Akun", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            
                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), thickness = 1.dp)
                            
                            // Stats Badges Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Streak Badge
                                    Box(
                                        modifier = Modifier
                                            .background(Color(0xFFFFECEB), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "🔥 $streak Hari Streak",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color(0xFFDF2E2E)
                                        )
                                    }
                                    
                                    // Solved count badge
                                    Box(
                                        modifier = Modifier
                                            .background(Color(0xFFE3F2FD), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "solusi: $solvedCount",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color(0xFF1E88E5)
                                        )
                                    }
                                }
                                
                                // Subscription plan badge
                                val planBadgeColor = when {
                                    plan.contains("Tahunan") -> Color(0xFF7C3AED)
                                    plan.contains("Bulanan") -> Color(0xFFD97706)
                                    plan.contains("Mingguan") -> Color(0xFF059669)
                                    else -> Color(0xFF6B7280)
                                }
                                val planBadgeBg = when {
                                    plan.contains("Tahunan") -> Color(0xFFF3E8FF)
                                    plan.contains("Bulanan") -> Color(0xFFFEF3C7)
                                    plan.contains("Mingguan") -> Color(0xFFD1FAE5)
                                    else -> Color(0xFFF3F4F6)
                                }
                                Box(
                                    modifier = Modifier
                                        .background(planBadgeBg, RoundedCornerShape(20.dp))
                                        .border(1.dp, planBadgeColor.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (plan == "Gratis") "Gratis (Free)" else "👑 $plan",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        color = planBadgeColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
            
            // Register New Account Button
            OutlinedButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("tambah_akun_baru_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = "Daftarkan Siswa Baru",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            
            Spacer(modifier = Modifier.height(48.dp))
        }
    }
    
    // 1. Add Account Dialog
    if (showAddDialog) {
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("Tambah Rekening Akun 🧑‍🏫", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Lengkap Siswa") },
                        modifier = Modifier.fillMaxWidth().testTag("add_account_name_input"),
                        singleLine = true,
                        placeholder = { Text("Misal: Budi Santoso") }
                    )
                    
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Surel / Email") },
                        modifier = Modifier.fillMaxWidth().testTag("add_account_email_input"),
                        singleLine = true,
                        placeholder = { Text("budi@gmail.com") }
                    )
                    
                    OutlinedTextField(
                        value = school,
                        onValueChange = { school = it },
                        label = { Text("Sekolah / Instansi / Kelas") },
                        modifier = Modifier.fillMaxWidth().testTag("add_account_school_input"),
                        singleLine = true,
                        placeholder = { Text("SMA Negeri 1 Jakarta") }
                    )
                    
                    Text("Pilih Warna Karakter Avatar", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        colors.forEach { hex ->
                            val parsedColor = Color(android.graphics.Color.parseColor(hex))
                            val isSelected = selectedColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(parsedColor, CircleShape)
                                    .border(
                                        width = if (isSelected) 3.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColorHex = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.trim().isEmpty() || email.trim().isEmpty() || school.trim().isEmpty()) {
                            Toast.makeText(context, "Harap lengkapi semua isian formulir!", Toast.LENGTH_SHORT).show()
                        } else {
                            onAddAccount(name, email, school, selectedColorHex)
                            name = ""
                            email = ""
                            school = ""
                            showAddDialog = false
                            Toast.makeText(context, "Akun baru berhasil ditambahkan! 🎓", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("save_account_confirm_button")
                ) {
                    Text("Daftar & Masuk", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
    
    // 2. Edit Account Dialog
    if (showEditDialog && selectedAccountToEdit != null) {
        val context = LocalContext.current
        val editingAcc = selectedAccountToEdit!!
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("Ubah Biodata Akun 📝", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Nama Lengkap Siswa") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_account_name_input"),
                        singleLine = true
                    )
                    
                    OutlinedTextField(
                        value = editEmail,
                        onValueChange = { editEmail = it },
                        label = { Text("Surel / Email") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_account_email_input"),
                        singleLine = true
                    )
                    
                    OutlinedTextField(
                        value = editSchool,
                        onValueChange = { editSchool = it },
                        label = { Text("Sekolah / Instansi / Kelas") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_account_school_input"),
                        singleLine = true
                    )
                    
                    Text("Pilih Warna Karakter Avatar", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        colors.forEach { hex ->
                            val parsedColor = Color(android.graphics.Color.parseColor(hex))
                            val isSelected = editAvatarColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(parsedColor, CircleShape)
                                    .border(
                                        width = if (isSelected) 3.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { editAvatarColorHex = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editName.trim().isEmpty() || editEmail.trim().isEmpty() || editSchool.trim().isEmpty()) {
                            Toast.makeText(context, "Harap lengkapi semua isian formulir!", Toast.LENGTH_SHORT).show()
                        } else {
                            val updatedAccount = editingAcc.copy(
                                name = editName,
                                email = editEmail,
                                school = editSchool,
                                avatarColorHex = editAvatarColorHex
                            )
                            onEditAccount(updatedAccount)
                            showEditDialog = false
                            selectedAccountToEdit = null
                            Toast.makeText(context, "Profil berhasil diperbarui! 🎓", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("edit_account_confirm_button")
                ) {
                    Text("Simpan Perubahan", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEditDialog = false
                        selectedAccountToEdit = null
                    }
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // 3. Delete Confirmation Dialog
    if (showDeleteConfirmDialog && selectedAccountToDelete != null) {
        val deletingAcc = selectedAccountToDelete!!
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("Hapus Profil Belajar?", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Anda akan menghapus profil belajar berikut:")
                    Text(deletingAcc.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("Sekolah: " + deletingAcc.school, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Peringatan: Seluruh data statistik streak harian, status paket langganan, dan riwayat belajar untuk akun ini akan dihapus permanen. Tindakan ini tidak dapat dibatalkan.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAccount(deletingAcc.id)
                        showDeleteConfirmDialog = false
                        selectedAccountToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("delete_account_confirm_button")
                ) {
                    Text("Hapus Permanen", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        selectedAccountToDelete = null
                    }
                ) {
                    Text("Batal")
                }
            }
        )
    }
}
