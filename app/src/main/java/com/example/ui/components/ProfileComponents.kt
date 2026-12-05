package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.UserProfile

@Composable
fun ProfileSettingsContent(
    profile: UserProfile,
    onSave: (name: String, company: String, department: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable { mutableStateOf(profile.name) }
    var company by rememberSaveable { mutableStateOf(profile.company) }
    var department by rememberSaveable { mutableStateOf(profile.department) }

    LaunchedEffect(profile) {
        name = profile.name
        company = profile.company
        department = profile.department
    }

    val trimmedName = name.trim()
    val trimmedCompany = company.trim()
    val trimmedDepartment = department.trim()
    val hasChanges = trimmedName != profile.name ||
        trimmedCompany != profile.company ||
        trimmedDepartment != profile.department
    val hasAnyInput = trimmedName.isNotEmpty() || trimmedCompany.isNotEmpty() || trimmedDepartment.isNotEmpty()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.profile_settings_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ProfileFieldsForm(
            name = name,
            onNameChange = { name = it },
            company = company,
            onCompanyChange = { company = it },
            department = department,
            onDepartmentChange = { department = it },
            tagPrefix = "profile_settings"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (profile.hasAnyData || hasAnyInput) {
                OutlinedButton(
                    onClick = {
                        name = ""
                        company = ""
                        department = ""
                        if (profile.hasAnyData) {
                            onSave("", "", "")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("profile_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.profile_action_clear))
                }
            }

            Button(
                onClick = { onSave(trimmedName, trimmedCompany, trimmedDepartment) },
                enabled = hasChanges,
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
                    .testTag("profile_save_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

@Composable
fun ProfileOnboardingDialog(
    initialProfile: UserProfile,
    onSave: (name: String, company: String, department: String) -> Unit,
    onSkip: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialProfile.name) }
    var company by rememberSaveable { mutableStateOf(initialProfile.company) }
    var department by rememberSaveable { mutableStateOf(initialProfile.department) }

    val hasAnyInput = name.isNotBlank() || company.isNotBlank() || department.isNotBlank()

    AlertDialog(
        onDismissRequest = onSkip,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Badge,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(stringResource(R.string.profile_prompt_title))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.profile_prompt_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ProfileFieldsForm(
                    name = name,
                    onNameChange = { name = it },
                    company = company,
                    onCompanyChange = { company = it },
                    department = department,
                    onDepartmentChange = { department = it },
                    tagPrefix = "profile_prompt"
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.testTag("profile_prompt_skip_button")
            ) {
                Text(stringResource(R.string.profile_prompt_skip))
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), company.trim(), department.trim()) },
                enabled = hasAnyInput,
                modifier = Modifier.testTag("profile_prompt_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    )
}

@Composable
private fun ProfileFieldsForm(
    name: String,
    onNameChange: (String) -> Unit,
    company: String,
    onCompanyChange: (String) -> Unit,
    department: String,
    onDepartmentChange: (String) -> Unit,
    tagPrefix: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 120) onNameChange(it) },
            label = { Text(stringResource(R.string.profile_field_name)) },
            placeholder = { Text(stringResource(R.string.profile_field_name_placeholder)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.PersonOutline,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_name_input")
        )

        OutlinedTextField(
            value = company,
            onValueChange = { if (it.length <= 120) onCompanyChange(it) },
            label = { Text(stringResource(R.string.profile_field_company)) },
            placeholder = { Text(stringResource(R.string.profile_field_company_placeholder)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Business,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_company_input")
        )

        OutlinedTextField(
            value = department,
            onValueChange = { if (it.length <= 120) onDepartmentChange(it) },
            label = { Text(stringResource(R.string.profile_field_department)) },
            placeholder = { Text(stringResource(R.string.profile_field_department_placeholder)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Groups,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_department_input")
        )
    }
}
