package com.ninemensmorris.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemensmorris.app.ui.theme.FlatPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesBottomSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FlatPalette.BoardSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(FlatPalette.Border, CircleShape)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "HOW TO PLAY",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = FlatPalette.TextPrimary
            )

            Text(
                text = "Two players begin with 9 pieces each on a 24-point board. Form horizontal or vertical lines of three (mills) to remove opponent pieces.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = FlatPalette.TextSecondary
            )

            RuleSection(
                badge = "1",
                title = "Phase 1 · Placing",
                body = "Players take turns placing one piece onto any empty intersection until all 18 pieces have been placed."
            )

            RuleSection(
                badge = "2",
                title = "Phase 2 · Moving",
                body = "Slide one of your pieces along a board line to an adjacent empty intersection. You may break a mill and reform it on a later turn to capture again."
            )

            RuleSection(
                badge = "3",
                title = "Phase 3 · Flying (Optional)",
                body = "When Flying is enabled and you are down to exactly 3 pieces, your pieces may jump to any empty intersection on the board."
            )

            RuleSection(
                badge = "★",
                title = "Mills & Capturing",
                body = "Completing a line of 3 lets you remove 1 opponent piece. Pieces inside an opponent's mill cannot be removed unless every opponent piece is in a mill."
            )

            RuleSection(
                badge = "✓",
                title = "Winning & Draws",
                body = "Win by reducing your opponent to 2 pieces (after placement) or leaving them with no legal move. Threefold repetition or 50 moves without capture ends in a draw."
            )

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun RuleSection(
    badge: String,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(FlatPalette.Background, RoundedCornerShape(14.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(FlatPalette.PlayerOne, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badge,
                color = FlatPalette.BoardSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = FlatPalette.TextPrimary
            )
            Text(
                text = body,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = FlatPalette.TextSecondary
            )
        }
    }
}
