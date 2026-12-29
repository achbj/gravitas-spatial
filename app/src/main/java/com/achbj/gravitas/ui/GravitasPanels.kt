package com.achbj.gravitas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.achbj.gravitas.model.AiArchitectResponse
import com.achbj.gravitas.model.EngineeringChallenge
import com.achbj.gravitas.model.LabFinding
import com.achbj.gravitas.model.LabFindingSeverity
import com.achbj.gravitas.model.MissionStatus
import com.achbj.gravitas.model.PhysicsLabTelemetry
import com.achbj.gravitas.model.PlanetGravity
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import kotlin.math.roundToInt

private val PanelShape = RoundedCornerShape(28.dp)
private val CardShape = RoundedCornerShape(16.dp)
private val ChipShape = RoundedCornerShape(12.dp)

@Composable
fun LabControlsPanel(
    telemetry: PhysicsLabTelemetry,
    onSelectChallenge: (EngineeringChallenge) -> Unit,
    onSelectGravity: (PlanetGravity) -> Unit,
    onAdjustElevation: (Float) -> Unit,
    onAdjustSpeed: (Float) -> Unit,
    onFireCannon: () -> Unit,
    onResetBaseline: () -> Unit,
    onSpawnSandboxPiece: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .backgroundMaterial(enable = true, style = Material.Regular)
            .border(1.dp, PicoTheme.colorScheme.dividerLine, PanelShape)
            .padding(22.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Gravitas Spatial",
                style = PicoTheme.typography.titleLarge,
                color = PicoTheme.colorScheme.labelPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "AI Structural Physics Lab · Gen ${telemetry.generation} · ${"%.1f".format(telemetry.totalMassKg)} kg",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        // Engineering Challenges
        SectionTitle("Engineering Missions")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EngineeringChallenge.entries.forEach { ch ->
                SelectableChip(
                    label = ch.title,
                    selected = ch == telemetry.challenge,
                    modifier = Modifier.weight(1f),
                    contentDesc = "Challenge ${ch.title}",
                    onClick = { onSelectChallenge(ch) },
                )
            }
        }

        // Planetary Gravity Field Switcher (bends 3D cyan trajectory arc live!)
        SectionTitle("Planetary Gravity Field (${"%.2f".format(telemetry.planet.gravityY)} m/s²)")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PlanetGravity.entries.forEach { p ->
                Button(
                    onClick = { onSelectGravity(p) },
                    size = ButtonDefaults.Regular,
                    colors = if (p == telemetry.planet) {
                        ButtonDefaults.buttonColors(
                            containerColor = PicoTheme.colorScheme.interaction,
                            contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Set Gravity ${p.label}" },
                ) {
                    Text(p.label, maxLines = 1)
                }
            }
        }

        // Articulated Rail-Cannon Aiming Controls
        SectionTitle(
            "Rail-Cannon: ${telemetry.cannon.elevationDeg.roundToInt()}° · ${"%.1f".format(telemetry.cannon.speedMs)} m/s (${"%.0f".format(telemetry.cannon.muzzleKineticJ)} J)",
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = { onAdjustElevation(-5f) },
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Lower Cannon Elevation" },
            ) { Text("Elev -5°", maxLines = 1) }
            Button(
                onClick = { onAdjustElevation(5f) },
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Raise Cannon Elevation" },
            ) { Text("Elev +5°", maxLines = 1) }
            Button(
                onClick = { onAdjustSpeed(-0.8f) },
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Decrease Cannon Speed" },
            ) { Text("Vel -", maxLines = 1) }
            Button(
                onClick = { onAdjustSpeed(0.8f) },
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Increase Cannon Speed" },
            ) { Text("Vel +", maxLines = 1) }
        }

        // Primary Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onFireCannon,
                size = ButtonDefaults.Regular,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PicoTheme.colorScheme.interaction,
                    contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                ),
                modifier = Modifier
                    .weight(1.25f)
                    .semantics { contentDescription = "Fire Rail Cannon" },
            ) {
                Text("Fire Cannon", maxLines = 1)
            }
            Button(
                onClick = onResetBaseline,
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(0.85f)
                    .semantics { contentDescription = "Reset Baseline Challenge" },
            ) {
                Text("Gen 1 Reset", maxLines = 1)
            }
        }

        // Sandbox Builder Spawners
        SectionTitle("Drop Sandbox Fortifications")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = { onSpawnSandboxPiece("shock_bumper") },
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Spawn Shock Bumper" },
            ) { Text("+ Bumper", maxLines = 1) }
            Button(
                onClick = { onSpawnSandboxPiece("walnut_block") },
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Spawn Walnut Ballast" },
            ) { Text("+ Ballast", maxLines = 1) }
            Button(
                onClick = { onSpawnSandboxPiece("stone_pier") },
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Spawn Stone Pier" },
            ) { Text("+ Pier", maxLines = 1) }
        }

        Text(
            text = "Cyan 3D arc previews real gravity trajectory. Pinch or drag any block directly on the optical bench.",
            style = PicoTheme.typography.bodyTiny,
            color = PicoTheme.colorScheme.labelTertiary,
        )
    }
}

@Composable
fun LabTelemetryPanel(
    telemetry: PhysicsLabTelemetry,
    response: AiArchitectResponse,
    isRedesigning: Boolean,
    providerBadge: String,
    onAiRedesignAndBuild: () -> Unit,
    onRebuildCurrentGen: () -> Unit,
) {
    val statusColor = when (telemetry.missionStatus) {
        MissionStatus.READY -> PicoTheme.colorScheme.interaction
        MissionStatus.PASSED -> PicoTheme.colorScheme.interaction
        MissionStatus.FAILED -> PicoTheme.colorScheme.error
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .backgroundMaterial(enable = true, style = Material.Regular)
            .border(1.dp, PicoTheme.colorScheme.dividerLine, PanelShape)
            .padding(22.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header + High-contrast Mission Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Structural Architect",
                    style = PicoTheme.typography.titleLarge,
                    color = PicoTheme.colorScheme.labelPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$providerBadge · Gen ${telemetry.generation}",
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(statusColor)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = telemetry.missionStatus.badgeText,
                    style = PicoTheme.typography.labelLarge,
                    color = PicoTheme.colorScheme.labelPrimaryLight,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        // 4 Live Physics Metric Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricTile("Integrity", "${telemetry.structuralIntegrityPct}%", Modifier.weight(1f))
            MetricTile("Impacts", "${telemetry.collisionCount}", Modifier.weight(0.9f))
            MetricTile("Impulse", "${"%.1f".format(telemetry.peakImpulseNs)}Ns", Modifier.weight(1.1f))
            MetricTile("Kinetic", "${"%.0f".format(telemetry.kineticEnergyJ)}J", Modifier.weight(0.95f))
        }

        // Core Objective Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ChipShape)
                .background(PicoTheme.colorScheme.fillSecondary)
                .border(1.dp, PicoTheme.colorScheme.dividerLine, ChipShape)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (telemetry.reactorCoreIntact) {
                    "Sapphire Core: SEATED"
                } else {
                    "Sapphire Core: DROPPED (${"%.2f".format(telemetry.reactorDropMeters)} m)"
                },
                style = PicoTheme.typography.bodySmall,
                color = if (telemetry.reactorCoreIntact) PicoTheme.colorScheme.interaction else PicoTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "U: ${"%.0f".format(telemetry.potentialEnergyJ)} J",
                style = PicoTheme.typography.labelMedium,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        // Closed-Loop AI Redesign Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onAiRedesignAndBuild,
                enabled = !isRedesigning,
                size = ButtonDefaults.Regular,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PicoTheme.colorScheme.interaction,
                    contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                ),
                modifier = Modifier
                    .weight(1.3f)
                    .semantics { contentDescription = "AI Diagnose And Redesign Structure" },
            ) {
                Text(if (isRedesigning) "Designing Gen ${telemetry.generation + 1}..." else "AI Redesign & Build", maxLines = 1)
            }
            Button(
                onClick = onRebuildCurrentGen,
                enabled = !isRedesigning,
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(0.8f)
                    .semantics { contentDescription = "Rebuild Current Generation" },
            ) {
                Text("Rebuild", maxLines = 1)
            }
        }

        // AI Diagnosis & Rationale
        Text(
            text = "${response.headline}: ${response.recommendation}",
            style = PicoTheme.typography.bodySmall,
            color = PicoTheme.colorScheme.labelPrimary,
        )

        // Findings List
        SectionTitle("Live Physics & AI Diagnostics (${response.findings.size})")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            response.findings.forEach { finding ->
                FindingCard(finding)
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = PicoTheme.typography.labelLarge,
        color = PicoTheme.colorScheme.labelSecondary,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    contentDesc: String = label,
    onClick: () -> Unit,
) {
    val bg = if (selected) PicoTheme.colorScheme.interaction else PicoTheme.colorScheme.fillSecondary
    val fg = if (selected) PicoTheme.colorScheme.labelPrimaryLight else PicoTheme.colorScheme.labelPrimary
    Box(
        modifier = modifier
            .clip(ChipShape)
            .background(bg)
            .border(1.dp, PicoTheme.colorScheme.dividerLine, ChipShape)
            .spatialHoverEffect()
            .clickable(onClick = onClick)
            .semantics { contentDescription = contentDesc }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = PicoTheme.typography.labelMedium,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(PicoTheme.colorScheme.fillSecondary)
            .semantics(mergeDescendants = true) { contentDescription = "$value $label" }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = PicoTheme.typography.titleSmall,
            color = PicoTheme.colorScheme.labelPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(
            text = label,
            style = PicoTheme.typography.bodyTiny,
            color = PicoTheme.colorScheme.labelSecondary,
        )
    }
}

@Composable
private fun FindingCard(finding: LabFinding) {
    val color = when (finding.severity) {
        LabFindingSeverity.CRITICAL -> PicoTheme.colorScheme.error
        LabFindingSeverity.WARNING -> PicoTheme.colorScheme.alert
        LabFindingSeverity.PASS -> PicoTheme.colorScheme.interaction
    }
    val tag = when (finding.severity) {
        LabFindingSeverity.CRITICAL -> "FAIL"
        LabFindingSeverity.WARNING -> "IMPACT"
        LabFindingSeverity.PASS -> "PASS"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(PicoTheme.colorScheme.fillSecondary)
            .border(1.dp, color.copy(alpha = 0.65f), CardShape)
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "[$tag] ${finding.title}",
                style = PicoTheme.typography.labelLarge,
                color = color,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = finding.metric,
                style = PicoTheme.typography.bodyTiny,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }
        Text(
            text = finding.detail,
            style = PicoTheme.typography.bodySmall,
            color = PicoTheme.colorScheme.labelPrimary,
        )
    }
}
