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
import com.achbj.gravitas.model.LabAiReport
import com.achbj.gravitas.model.LabExperiment
import com.achbj.gravitas.model.LabFinding
import com.achbj.gravitas.model.LabFindingSeverity
import com.achbj.gravitas.model.PhysicsLabTelemetry
import com.achbj.gravitas.model.PlanetGravity
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material

private val PanelShape = RoundedCornerShape(28.dp)
private val CardShape = RoundedCornerShape(16.dp)
private val ChipShape = RoundedCornerShape(12.dp)

@Composable
fun LabControlsPanel(
    telemetry: PhysicsLabTelemetry,
    reinforced: Boolean,
    onSelectExperiment: (LabExperiment) -> Unit,
    onSelectGravity: (PlanetGravity) -> Unit,
    onRunPrimaryAction: () -> Unit,
    onResetLab: () -> Unit,
    onSpawnSteelBall: () -> Unit,
    onSpawnElasticCube: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .backgroundMaterial(enable = true, style = Material.Regular)
            .border(1.dp, PicoTheme.colorScheme.dividerLine, PanelShape)
            .padding(22.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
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
                text = "Multi-Gravity 3D Physics Lab · ${telemetry.activeDynamicCount} bodies · ${"%.1f".format(telemetry.totalMassKg)} kg",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        // Experiment selector
        SectionTitle("Physics Experiments")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LabExperiment.entries.forEach { exp ->
                SelectableChip(
                    label = exp.title,
                    selected = exp == telemetry.experiment,
                    modifier = Modifier.weight(1f),
                    contentDesc = "Experiment ${exp.title}",
                    onClick = { onSelectExperiment(exp) },
                )
            }
        }
        Text(
            text = telemetry.experiment.subtitle,
            style = PicoTheme.typography.bodySmall,
            color = PicoTheme.colorScheme.labelSecondary,
        )

        // Planetary Gravity Field Switcher (native PhysicsWorldComponent.gravity)
        SectionTitle("Planetary Gravity Field")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PlanetGravity.entries.forEach { planet ->
                Button(
                    onClick = { onSelectGravity(planet) },
                    size = ButtonDefaults.Regular,
                    colors = if (planet == telemetry.planet) {
                        ButtonDefaults.buttonColors(
                            containerColor = PicoTheme.colorScheme.interaction,
                            contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Set Gravity ${planet.label}" },
                ) {
                    Text(planet.label, maxLines = 1)
                }
            }
        }
        Text(
            text = "${telemetry.planet.label}: ${"%.2f".format(telemetry.planet.gravityY)} m/s² (${telemetry.planet.gRatio}) — ${telemetry.planet.description}",
            style = PicoTheme.typography.bodyTiny,
            color = PicoTheme.colorScheme.labelSecondary,
        )

        // Primary Physics Action Buttons (Native SpatialUI Buttons for reliable A11Y & spatial click)
        SectionTitle("Live Kinetic Launcher")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onRunPrimaryAction,
                size = ButtonDefaults.Regular,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PicoTheme.colorScheme.interaction,
                    contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                ),
                modifier = Modifier
                    .weight(1.25f)
                    .semantics { contentDescription = "Run Physics Action ${telemetry.experiment.actionLabel}" },
            ) {
                Text(telemetry.experiment.actionLabel, maxLines = 1)
            }
            Button(
                onClick = onResetLab,
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(0.85f)
                    .semantics { contentDescription = "Reset Physics Lab" },
            ) {
                Text("Reset Lab", maxLines = 1)
            }
        }

        // Specimen spawners
        SectionTitle("Drop Extra Specimens")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onSpawnSteelBall,
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Spawn Steel Cannonball" },
            ) {
                Text("+ 8kg Steel Ball", maxLines = 1)
            }
            Button(
                onClick = onSpawnElasticCube,
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Spawn Elastic Bounce Cube" },
            ) {
                Text("+ Bounce Cube", maxLines = 1)
            }
        }

        val statusBadge = if (reinforced) "Reinforced Buttress Mode Active" else "Standard Arch Mode"
        Text(
            text = "$statusBadge · Pinch or drag any block directly on the optical bench.",
            style = PicoTheme.typography.bodyTiny,
            color = PicoTheme.colorScheme.labelTertiary,
        )
    }
}

@Composable
fun LabTelemetryPanel(
    telemetry: PhysicsLabTelemetry,
    report: LabAiReport,
    isAnalyzing: Boolean,
    onRunAiAnalysis: () -> Unit,
    onReinforceAndReset: () -> Unit,
) {
    val integrityColor = when {
        telemetry.structuralIntegrityPct >= 80 -> PicoTheme.colorScheme.interaction
        telemetry.structuralIntegrityPct >= 50 -> PicoTheme.colorScheme.alert
        else -> PicoTheme.colorScheme.error
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .backgroundMaterial(enable = true, style = Material.Regular)
            .border(1.dp, PicoTheme.colorScheme.dividerLine, PanelShape)
            .padding(22.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + High-contrast Structural Integrity Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Physics Telemetry",
                    style = PicoTheme.typography.titleLarge,
                    color = PicoTheme.colorScheme.labelPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${report.sourceLabel} · ${report.headline}",
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(integrityColor)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${telemetry.structuralIntegrityPct}%",
                    style = PicoTheme.typography.titleMedium,
                    color = PicoTheme.colorScheme.labelPrimaryLight,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // 4 Live Physics Metric Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricTile("Gravity", "${"%.1f".format(telemetry.planet.gravityY)}", Modifier.weight(1f))
            MetricTile("Impacts", "${telemetry.collisionCount}", Modifier.weight(1f))
            MetricTile("Impulse", "${"%.1f".format(telemetry.peakImpulseNs)}Ns", Modifier.weight(1.1f))
            MetricTile("Kinetic", "${"%.1f".format(telemetry.kineticEnergyJ)}J", Modifier.weight(1f))
        }

        // Real-time Speed & Energy bar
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
                text = "Peak v: ${"%.2f".format(telemetry.peakSpeedMs)} m/s · U: ${"%.1f".format(telemetry.potentialEnergyJ)} J",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
            )
            Text(
                text = if (telemetry.peakSpeedMs > 0.08f) "SIMULATING" else "SETTLED",
                style = PicoTheme.typography.labelMedium,
                color = if (telemetry.peakSpeedMs > 0.08f) PicoTheme.colorScheme.alert else PicoTheme.colorScheme.interaction,
                fontWeight = FontWeight.Bold,
            )
        }

        // AI Lab Engineer Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onRunAiAnalysis,
                enabled = !isAnalyzing,
                size = ButtonDefaults.Regular,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Run AI Physics Analysis" },
            ) {
                Text(if (isAnalyzing) "Analyzing..." else "AI Lab Report")
            }
            Button(
                onClick = onReinforceAndReset,
                enabled = !isAnalyzing,
                size = ButtonDefaults.Regular,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PicoTheme.colorScheme.interaction,
                    contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                ),
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Reinforce And Reset Structure" },
            ) {
                Text("Reinforce Arch")
            }
        }

        // Summary + Recommendation
        Text(
            text = "${report.summary} ${report.recommendation}",
            style = PicoTheme.typography.bodySmall,
            color = PicoTheme.colorScheme.labelPrimary,
        )

        // Findings cards
        SectionTitle("Live Mechanics Analysis (${report.findings.size})")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            report.findings.forEach { finding ->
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
            .padding(horizontal = 10.dp, vertical = 9.dp),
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
        LabFindingSeverity.INFO -> PicoTheme.colorScheme.interaction
    }
    val tag = when (finding.severity) {
        LabFindingSeverity.CRITICAL -> "COLLAPSE"
        LabFindingSeverity.WARNING -> "ACTIVE"
        LabFindingSeverity.INFO -> "OK"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(PicoTheme.colorScheme.fillSecondary)
            .border(1.dp, color.copy(alpha = 0.65f), CardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
