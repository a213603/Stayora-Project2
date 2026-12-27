
package com.example.lab2

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lab2.data.firebase.CloudStay
import com.example.lab2.viewmodel.FirestoreViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityStaysScreen(
    onBackClick: () -> Unit,
    firestoreViewModel: FirestoreViewModel = viewModel()
) {
    val stays by firestoreViewModel.sharedStays.collectAsState()
    val isLoading by firestoreViewModel.isLoading.collectAsState()
    val message by firestoreViewModel.message.collectAsState()
    val isSignedIn by firestoreViewModel.isSignedIn.collectAsState()

    var showUploadDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Community Stays") },
                navigationIcon = {
                    TextButton(onClick = onBackClick) {
                        Text("Back")
                    }
                }
            )
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {

            Text(
                text = "Discover accommodations shared with the Stayora community.",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { firestoreViewModel.signIn() },
                enabled = !isLoading && !isSignedIn,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (isSignedIn) "Connected to Firebase"
                    else "Connect to Firebase"
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = { showUploadDialog = true },
                enabled = isSignedIn && !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Share an Accommodation")
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = { firestoreViewModel.loadSharedStays() },
                enabled = isSignedIn && !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Refresh Community Stays")
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(8.dp))
            }

            message?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            HorizontalDivider()

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Shared Accommodations (${stays.size})",
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (stays.isEmpty()) {
                Text(
                    text = "No shared accommodations found yet.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(stays, key = { it.id }) { stay ->
                        CommunityStayCard(stay = stay)
                    }
                }
            }
        }
    }

    if (showUploadDialog) {
        UploadStayDialog(
            onDismiss = { showUploadDialog = false },
            onUpload = { stay ->
                firestoreViewModel.uploadStay(stay)
                showUploadDialog = false
            }
        )
    }
}

@Composable
private fun UploadStayDialog(
    onDismiss: () -> Unit,
    onUpload: (CloudStay) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var rating by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var nearestStation by remember { mutableStateOf("") }
    var transportType by remember { mutableStateOf("") }
    var distanceKm by remember { mutableStateOf("") }
    var walkingMinutes by remember { mutableStateOf("") }

    val requiredFieldsFilled =
        title.isNotBlank() &&
                city.isNotBlank() &&
                price.isNotBlank() &&
                rating.isNotBlank() &&
                description.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Share an Accommodation")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 450.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Enter the accommodation details to share with the community.",
                    style = MaterialTheme.typography.bodySmall
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Accommodation Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("Price (RM) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rating,
                    onValueChange = { rating = it },
                    label = { Text("Rating *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description *") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )

                OutlinedTextField(
                    value = nearestStation,
                    onValueChange = { nearestStation = it },
                    label = { Text("Nearest Station / Stop") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = transportType,
                    onValueChange = { transportType = it },
                    label = { Text("Transport Type") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = distanceKm,
                    onValueChange = { distanceKm = it },
                    label = { Text("Distance (km)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = walkingMinutes,
                    onValueChange = { walkingMinutes = it },
                    label = { Text("Walking Time (minutes)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "* Required fields",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = requiredFieldsFilled,
                onClick = {
                    val newStay = CloudStay(
                        title = title.trim(),
                        city = city.trim(),
                        price = price.trim(),
                        rating = rating.trim(),
                        description = description.trim(),
                        nearestStation = nearestStation.trim(),
                        transportType = transportType.trim(),
                        distanceKm = distanceKm.trim(),
                        walkingMinutes = walkingMinutes.trim()
                    )

                    onUpload(newStay)
                }
            ) {
                Text("Upload")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CommunityStayCard(stay: CloudStay) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = stay.title,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = stay.city,
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text("Price: RM ${stay.price}")
            Text("Rating: ${stay.rating}")
            Text("Nearest station: ${stay.nearestStation}")
            Text("Transport: ${stay.transportType}")
            Text("Distance: ${stay.distanceKm}")
            Text("Walking time: ${stay.walkingMinutes}")

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stay.description,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
