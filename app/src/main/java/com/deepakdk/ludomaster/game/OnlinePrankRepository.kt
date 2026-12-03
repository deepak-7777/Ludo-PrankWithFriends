package com.deepakdk.ludomaster.game

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import java.security.SecureRandom
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction

data class OnlinePrankGameConfig(
    val hostUid: String,
    val hostName: String,
    val playerCount: Int,
    val gameMode: String,
    val teamUpMode: Boolean,
    val boardId: String,
    val playerNames: ArrayList<String>,
    val diceBlockRules: IntArray,
    val blockSixRules: BooleanArray,
    val blockCaptureRules: BooleanArray,
    val blockFinishRules: BooleanArray,
    val deactivateHostCaptureRules: BooleanArray,
    val disableSafeCellsRules: BooleanArray
)

class OnlinePrankRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val realtimeDatabase: FirebaseDatabase = FirebaseDatabase.getInstance()
) {

    companion object {
        private const val COLLECTION_NAME = "onlinePrankGames"
        private const val CODE_LENGTH = 6
        private const val MAX_ATTEMPTS = 5
        private const val TURN_SECONDS = 15L

        private const val CODE_CHARACTERS =
            "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        private val random = SecureRandom()

        private val ALL_COLORS =
            listOf("RED", "GREEN", "YELLOW", "BLUE")
    }

    // ---------------------------------------------------------
    // COMMON HELPERS
    // ---------------------------------------------------------

    private fun getPlayerColors(playerCount: Int): List<String> {
        return when (playerCount) {
            2 -> listOf("RED", "YELLOW")
            3 -> listOf("RED", "GREEN", "YELLOW")
            4 -> listOf("RED", "GREEN", "YELLOW", "BLUE")
            else -> throw IllegalArgumentException("Invalid player count")
        }
    }

    private fun readIntMap(value: Any?): MutableMap<String, Int> {
        val result = mutableMapOf<String, Int>()

        (value as? Map<*, *>)?.forEach { (key, rawValue) ->
            result[key.toString()] =
                (rawValue as? Number)?.toInt() ?: 0
        }

        ALL_COLORS.forEach { color ->
            if (color !in result) result[color] = 0
        }

        return result
    }

    private fun readStringSet(value: Any?): MutableSet<String> {
        return (value as? List<*>)
            ?.map { it.toString().uppercase() }
            ?.toMutableSet()
            ?: mutableSetOf()
    }

    private fun copyState(state: Map<*, *>): MutableMap<String, Any> {
        return state.entries.associate {
            it.key.toString() to (it.value ?: "")
        }.toMutableMap()
    }

    private fun newTurnDeadline(): Timestamp {
        return Timestamp(
            System.currentTimeMillis() / 1000 + TURN_SECONDS,
            0
        )
    }

    private fun getNextPlayerIndex(
        activeColors: List<String>,
        currentIndex: Int,
        finishedColors: Set<String>,
        teamUpMode: Boolean,
        deactivatedColors: Set<String>,
        skipTurns: MutableMap<String, Int>
    ): Int {

        val teamOne = listOf("RED", "YELLOW")
        val teamTwo = listOf("GREEN", "BLUE")

        for (step in 1..(activeColors.size * 6)) {

            val candidateIndex =
                (currentIndex + step) % activeColors.size

            val candidateColor = activeColors[candidateIndex]

            if (candidateColor in deactivatedColors) continue

            val canPlay = if (candidateColor !in finishedColors) {
                true
            } else if (teamUpMode) {

                val team = if (candidateColor in teamOne) {
                    teamOne
                } else {
                    teamTwo
                }

                team.any {
                    it != candidateColor &&
                            it !in finishedColors &&
                            it !in deactivatedColors
                }

            } else {
                false
            }

            if (!canPlay) continue

            val remainingSkips =
                skipTurns[candidateColor] ?: 0

            if (remainingSkips > 0) {
                skipTurns[candidateColor] = remainingSkips - 1
                continue
            }

            return candidateIndex
        }

        throw IllegalStateException("No active player is available")
    }

    private fun getPlayerUidForColor(
        players: Map<*, *>,
        color: String
    ): String? {
        return players.entries.firstOrNull {
            val data = it.value as? Map<*, *>
            data?.get("color")?.toString() == color
        }?.key?.toString()
    }

    private fun getActiveColors(
        colors: List<String>,
        deactivatedColors: Set<String>
    ): List<String> {
        return colors.filter { it !in deactivatedColors }
    }

    // ---------------------------------------------------------
    // CREATE GAME
    // ---------------------------------------------------------

    fun createGame(
        config: OnlinePrankGameConfig,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (config.hostUid.isBlank()) {
            onError(IllegalArgumentException("Host UID is missing"))
            return
        }

        if (config.playerCount !in 2..4) {
            onError(IllegalArgumentException("Invalid player count"))
            return
        }

        if (config.playerNames.size < config.playerCount) {
            onError(IllegalArgumentException("Player names are incomplete"))
            return
        }

        createGameWithUniqueCode(
            config = config,
            attempt = 1,
            onSuccess = onSuccess,
            onError = onError
        )
    }

    private fun createGameWithUniqueCode(
        config: OnlinePrankGameConfig,
        attempt: Int,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val joinCode = generateJoinCode()

        val gameRef = firestore.collection(COLLECTION_NAME)
            .document(joinCode)

        val gameData = hashMapOf<String, Any>(
            "gameId" to joinCode,
            "joinCode" to joinCode,
            "hostUid" to config.hostUid,
            "hostName" to config.hostName,
            "playerCount" to config.playerCount,
            "gameMode" to config.gameMode,
            "teamUpMode" to config.teamUpMode,
            "prankMode" to "online",
            "boardId" to config.boardId,
            "playerNames" to config.playerNames,
            "playerColors" to getPlayerColors(config.playerCount),

            "players" to mapOf(
                config.hostUid to mapOf(
                    "uid" to config.hostUid,
                    "name" to config.hostName,
                    "color" to "RED",
                    "role" to "HOST",
                    "joinedOrder" to 0
                )
            ),

            "joinedCount" to 1,

            "prankRules" to hashMapOf(
                "diceBlockRules" to config.diceBlockRules.toList(),
                "blockSixRules" to config.blockSixRules.toList(),
                "blockCaptureRules" to config.blockCaptureRules.toList(),
                "blockFinishRules" to config.blockFinishRules.toList(),
                "deactivateHostCaptureRules" to
                        config.deactivateHostCaptureRules.toList(),
                "disableSafeCellsRules" to
                        config.disableSafeCellsRules.toList()
            ),

            "status" to "WAITING",
            "createdAt" to FieldValue.serverTimestamp()
        )

        firestore.runTransaction { transaction ->

            val existingDocument = transaction.get(gameRef)

            if (existingDocument.exists()) {
                false
            } else {
                transaction.set(gameRef, gameData)
                true
            }

        }.addOnSuccessListener { created ->

            if (created) {
                OnlinePrankExpiryManager.createExpiry(
                    joinCode = joinCode,
                    hostUid = config.hostUid,

                    onSuccess = {
                        onSuccess(joinCode)
                    },

                    onError = { exception ->
                        onError(exception)
                    }
                )
            } else if (attempt < MAX_ATTEMPTS) {
                createGameWithUniqueCode(
                    config,
                    attempt + 1,
                    onSuccess,
                    onError
                )

            } else {
                onError(
                    Exception(
                        "Could not generate a unique join code. Please try again."
                    )
                )
            }

        }.addOnFailureListener { exception ->
            onError(exception)
        }
    }

    private fun generateJoinCode(): String {
        return buildString {
            repeat(CODE_LENGTH) {
                append(
                    CODE_CHARACTERS[
                        random.nextInt(CODE_CHARACTERS.length)
                    ]
                )
            }
        }
    }

    // ---------------------------------------------------------
    // JOIN GAME
    // ---------------------------------------------------------

    data class JoinGameResult(
        val hostUid: String,
        val playerColor: String
    )

    fun joinGame(
        joinCode: String,
        playerUid: String,
        playerName: String,
        onSuccess: (JoinGameResult) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val normalizedCode = joinCode.trim().uppercase()

        if (playerUid.isBlank()) {
            onError(IllegalArgumentException("Player UID is missing"))
            return
        }

        val gameRef = firestore.collection(COLLECTION_NAME)
            .document(normalizedCode)

        firestore.runTransaction { transaction ->

            val snapshot = transaction.get(gameRef)

            if (!snapshot.exists()) {
                throw IllegalStateException("Invalid game code")
            }

            if (snapshot.getString("status") != "WAITING") {
                throw IllegalStateException(
                    "Game is no longer accepting players"
                )
            }

            val hostUid = snapshot.getString("hostUid")
                ?: throw IllegalStateException("Host information is missing")

            val maxPlayers =
                (snapshot.getLong("playerCount") ?: 0L).toInt()

            val colors = (snapshot.get("playerColors") as? List<*>)
                ?.map { it.toString() }
                ?: throw IllegalStateException("Player colors are missing")

            val rawPlayers =
                snapshot.get("players") as? Map<*, *>
                    ?: emptyMap<Any, Any>()

            val players = rawPlayers.entries.associate { entry ->

                entry.key.toString() to (
                        entry.value as? Map<*, *>
                            ?: emptyMap<Any, Any>()
                        ).entries.associate { field ->
                        field.key.toString() to field.value
                    }.toMutableMap()

            }.toMutableMap()

            val existingPlayer = players[playerUid]

            if (existingPlayer != null) {
                return@runTransaction JoinGameResult(
                    hostUid = hostUid,
                    playerColor = existingPlayer["color"]?.toString() ?: ""
                )
            }

            if (players.size >= maxPlayers) {
                throw IllegalStateException("This game is full")
            }

            val assignedColor = colors.firstOrNull { color ->
                players.values.none { player ->
                    player["color"]?.toString() == color
                }
            } ?: throw IllegalStateException("No player slot available")

            val nextOrder = (
                    players.values.maxOfOrNull {
                        (it["joinedOrder"] as? Number)?.toInt() ?: 0
                    } ?: 0
                    ) + 1

            players[playerUid] = mutableMapOf(
                "uid" to playerUid,
                "name" to playerName,
                "color" to assignedColor,
                "role" to "PLAYER",
                "joinedOrder" to nextOrder
            )

            transaction.update(gameRef, "players", players)
            transaction.update(gameRef, "joinedCount", players.size)

            JoinGameResult(
                hostUid = hostUid,
                playerColor = assignedColor
            )

        }.addOnSuccessListener { result ->
            onSuccess(result)
        }.addOnFailureListener { exception ->
            onError(exception)
        }
    }

    // ---------------------------------------------------------
    // LOBBY LISTENER
    // ---------------------------------------------------------

    fun listenToGame(
        joinCode: String,
        onUpdate: (DocumentSnapshot) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {

        return firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    onUpdate(snapshot)
                }
            }
    }

    // ---------------------------------------------------------
    // INITIAL GAME STATE
    // ---------------------------------------------------------

    private fun createInitialGameState(): Map<String, Any> {

        return hashMapOf(
            "currentPlayerIndex" to 0,
            "diceValue" to 0,

            "positions" to hashMapOf(
                "RED" to listOf(-1, -1, -1, -1),
                "GREEN" to listOf(-1, -1, -1, -1),
                "YELLOW" to listOf(-1, -1, -1, -1),
                "BLUE" to listOf(-1, -1, -1, -1)
            ),

            "finishedPlayers" to emptyList<String>(),
            "consecutiveSixes" to 0,
            "diceBlockCounters" to listOf(0, 0, 0, 0),

            "missCounts" to ALL_COLORS.associateWith { 0 },
            "remainingLives" to ALL_COLORS.associateWith { 3 },
            "skipTurns" to ALL_COLORS.associateWith { 0 },
            "deactivatedColors" to emptyList<String>(),

            "turnId" to 0,
            "turnDeadlineAt" to newTurnDeadline(),

            "lastAction" to "GAME_STARTED",
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    // ---------------------------------------------------------
    // START GAME
    // ---------------------------------------------------------

    fun startGame(
        joinCode: String,
        hostUid: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val gameRef = firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())

        firestore.runTransaction { transaction ->

            val snapshot = transaction.get(gameRef)

            if (!snapshot.exists()) {
                throw IllegalStateException("Game not found")
            }

            if (snapshot.getString("hostUid") != hostUid) {
                throw IllegalStateException(
                    "Only the host can start the game"
                )
            }

            if (snapshot.getString("status") != "WAITING") {
                throw IllegalStateException("Game has already started")
            }

            val playerCount =
                (snapshot.getLong("playerCount") ?: 0L).toInt()

            val joinedCount =
                (snapshot.getLong("joinedCount") ?: 0L).toInt()

            if (joinedCount != playerCount) {
                throw IllegalStateException(
                    "Waiting for all players to join"
                )
            }

            transaction.update(
                gameRef,
                mapOf(
                    "status" to "STARTED",
                    "startedBy" to hostUid,
                    "startedAt" to FieldValue.serverTimestamp(),
                    "gameState" to createInitialGameState()
                )
            )

        }.addOnSuccessListener {
            onSuccess()
        }.addOnFailureListener {
            onError(it)
        }
    }

    // ---------------------------------------------------------
// SAVE ONLINE PRANK PLAYER STATS (REALTIME DATABASE)
// ---------------------------------------------------------

    fun saveOnlinePlayerStats(
        gameId: String,
        playerUid: String,
        mode: String,
        rank: Int,
        won: Boolean,
        onComplete: (Boolean, Exception?) -> Unit
    ) {
        if (gameId.isBlank()) {
            onComplete(false, IllegalArgumentException("Game ID is missing"))
            return
        }

        if (playerUid.isBlank()) {
            onComplete(false, IllegalArgumentException("Player UID is missing"))
            return
        }

        if (mode !in listOf("2p", "3p", "4p", "teamUp")) {
            onComplete(false, IllegalArgumentException("Invalid game mode"))
            return
        }

        if (rank !in 1..4) {
            onComplete(false, IllegalArgumentException("Invalid player rank"))
            return
        }

        val statsRef = realtimeDatabase
            .getReference("onlinePrankStats")
            .child(playerUid)

        statsRef.runTransaction(object : Transaction.Handler {

            override fun doTransaction(currentData: MutableData): Transaction.Result {

                // Prevent counting the same game more than once for this user.
                val processedGame = currentData
                    .child("_processedGames")
                    .child(gameId)

                if (processedGame.value != null) {
                    return Transaction.abort()
                }

                val modeData = currentData.child(mode)

                fun increment(key: String, amount: Long) {
                    val oldValue = modeData
                        .child(key)
                        .getValue(Long::class.java) ?: 0L

                    modeData.child(key).value = oldValue + amount
                }

                increment("gamesPlayed", 1L)
                increment("gamesWon", if (won) 1L else 0L)
                increment("gamesLost", if (won) 0L else 1L)

                increment("firstPlace", if (rank == 1) 1L else 0L)
                increment("secondPlace", if (rank == 2) 1L else 0L)
                increment("thirdPlace", if (rank == 3) 1L else 0L)

                // Store the game ID in the same transaction as the stats.
                processedGame.value = true

                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: com.google.firebase.database.DatabaseError?,
                committed: Boolean,
                currentData: com.google.firebase.database.DataSnapshot?
            ) {
                if (error != null) {
                    onComplete(false, error.toException())
                    return
                }

                // committed=false also means this game was already processed.
                onComplete(committed, null)
            }

        }, false)
    }

    // ---------------------------------------------------------
    // GAME STATE LISTENER
    // ---------------------------------------------------------

    fun listenToGameState(
        joinCode: String,
        onUpdate: (Map<String, Any>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {

        return firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }

                val state =
                    snapshot?.get("gameState") as? Map<String, Any>

                if (state != null) {
                    onUpdate(state)
                }
            }
    }

    // ---------------------------------------------------------
    // SUBMIT PLAYER ACTION
    // ---------------------------------------------------------

    fun submitPlayerAction(
        joinCode: String,
        playerUid: String,
        playerColor: String,
        actionType: String,
        actionData: Map<String, Any>,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (playerUid.isBlank()) {
            onError(IllegalArgumentException("Player UID is missing"))
            return
        }

        if (playerColor !in ALL_COLORS) {
            onError(IllegalArgumentException("Invalid player color"))
            return
        }

        if (actionType !in listOf(
                "ROLL_DICE",
                "MOVE_PAWN",
                "PASS_TURN"
            )
        ) {
            onError(IllegalArgumentException("Invalid action type"))
            return
        }

        val gameRef = firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())

        val actionRef = gameRef.collection("actionRequests")
            .document()

        val actionDataMap = hashMapOf<String, Any>(
            "requestId" to actionRef.id,
            "playerUid" to playerUid,
            "playerColor" to playerColor,
            "actionType" to actionType,
            "actionData" to actionData,
            "status" to "PENDING",
            "createdAt" to FieldValue.serverTimestamp()
        )

        actionRef.set(actionDataMap)
            .addOnSuccessListener {
                onSuccess(actionRef.id)
            }
            .addOnFailureListener {
                onError(it)
            }
    }

    // ---------------------------------------------------------
    // HOST ACTION REQUEST LISTENER
    // ---------------------------------------------------------

    fun listenToActionRequests(
        joinCode: String,
        onUpdate: (DocumentSnapshot) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {

        val normalizedCode = joinCode.trim().uppercase()

        return firestore.collection(COLLECTION_NAME)
            .document(normalizedCode)
            .collection("actionRequests")
            .whereEqualTo("status", "PENDING")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshots, error ->

                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }

                if (snapshots == null) return@addSnapshotListener

                snapshots.documentChanges.forEach { change ->

                    val document = change.document

                    if (document.metadata.hasPendingWrites()) {
                        return@forEach
                    }

                    if (change.type != DocumentChange.Type.ADDED &&
                        change.type != DocumentChange.Type.MODIFIED
                    ) {
                        return@forEach
                    }

                    if (document.getString("status") != "PENDING") {
                        return@forEach
                    }

                    Log.d(
                        "ONLINE_DICE",
                        "Confirmed request: ${document.id}, " +
                                "type=${document.getString("actionType")}"
                    )

                    onUpdate(document)
                }
            }
    }

    // ---------------------------------------------------------
    // HOST STATE UPDATE
    // ---------------------------------------------------------

    fun updateGameStateAsHost(
        joinCode: String,
        hostUid: String,
        newState: Map<String, Any>,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val gameRef = firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())

        firestore.runTransaction { transaction ->

            val snapshot = transaction.get(gameRef)

            if (!snapshot.exists()) {
                throw IllegalStateException("Game not found")
            }

            if (snapshot.getString("hostUid") != hostUid) {
                throw IllegalStateException(
                    "Only host can update game state"
                )
            }

            if (snapshot.getString("status") != "STARTED") {
                throw IllegalStateException("Game is not running")
            }

            transaction.update(
                gameRef,
                mapOf(
                    "gameState" to newState,
                    "gameStateUpdatedAt" to FieldValue.serverTimestamp()
                )
            )

            true

        }.addOnSuccessListener {
            onSuccess()
        }.addOnFailureListener {
            onError(it)
        }
    }

    // ---------------------------------------------------------
    // PROCESS DICE REQUEST
    // ---------------------------------------------------------

    fun processDiceRollRequestAsHost(
        joinCode: String,
        hostUid: String,
        requestId: String,
        onSuccess: (Int) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val gameRef = firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())

        val requestRef = gameRef.collection("actionRequests")
            .document(requestId)

        firestore.runTransaction { transaction ->

            val gameSnapshot = transaction.get(gameRef)
            val requestSnapshot = transaction.get(requestRef)

            if (!gameSnapshot.exists()) {
                throw IllegalStateException("Game not found")
            }

            if (gameSnapshot.getString("hostUid") != hostUid) {
                throw IllegalStateException("Only host can process dice requests")
            }

            if (gameSnapshot.getString("status") != "STARTED") {
                throw IllegalStateException("Game is not running")
            }

            if (!requestSnapshot.exists() ||
                requestSnapshot.getString("status") != "PENDING"
            ) {
                throw IllegalStateException("Request already processed")
            }

            if (requestSnapshot.getString("actionType") != "ROLL_DICE") {
                throw IllegalStateException("Invalid action type")
            }

            val requestUid = requestSnapshot.getString("playerUid")
                ?: throw IllegalStateException("Player UID missing")

            val requestColor = requestSnapshot.getString("playerColor")
                ?: throw IllegalStateException("Player color missing")

            val players = gameSnapshot.get("players") as? Map<*, *>
                ?: throw IllegalStateException("Player information missing")

            val assignedPlayer = players[requestUid] as? Map<*, *>
                ?: throw IllegalStateException("Player is not in this game")

            if (assignedPlayer["color"]?.toString() != requestColor) {
                throw IllegalStateException("Player color does not match assignment")
            }

            val playerCount =
                (gameSnapshot.getLong("playerCount") ?: 0L).toInt()

            val activeColors = getPlayerColors(playerCount)

            val gameState = gameSnapshot.get("gameState") as? Map<*, *>
                ?: throw IllegalStateException("Game state missing")

            val currentPlayerIndex =
                (gameState["currentPlayerIndex"] as? Number)?.toInt() ?: 0

            if (currentPlayerIndex !in activeColors.indices) {
                throw IllegalStateException("Invalid current player")
            }

            val currentColor = activeColors[currentPlayerIndex]

            if (requestColor != currentColor) {
                throw IllegalStateException("It is not this player's turn")
            }

            val deactivatedColors = readStringSet(
                gameState["deactivatedColors"]
            )

            if (currentColor in deactivatedColors) {
                throw IllegalStateException("This player is deactivated")
            }

            val existingDiceValue =
                (gameState["diceValue"] as? Number)?.toInt() ?: 0

            if (existingDiceValue != 0) {
                throw IllegalStateException("Dice has already been rolled")
            }

            val prankRules =
                gameSnapshot.get("prankRules") as? Map<*, *>
                    ?: emptyMap<Any, Any>()

            val diceBlockRules =
                (prankRules["diceBlockRules"] as? List<*>)
                    ?.map { (it as? Number)?.toInt() ?: 0 }
                    ?: List(playerCount) { 0 }

            val oldCounters =
                (gameState["diceBlockCounters"] as? List<*>)
                    ?.map { (it as? Number)?.toInt() ?: 0 }
                    ?: List(4) { 0 }

            val ruleIndex = currentPlayerIndex

            val blockSetting =
                diceBlockRules.getOrElse(ruleIndex) { 0 }

            val blockedAttempts = when (blockSetting) {
                1 -> 5
                2 -> 10
                3 -> 15
                4 -> 20
                else -> 0
            }

            val oldCounter =
                oldCounters.getOrElse(ruleIndex) { 0 }.coerceAtLeast(0)

            val isSixBlocked =
                currentColor != "RED" &&
                        blockedAttempts > 0 &&
                        oldCounter < blockedAttempts

            val diceValue = if (isSixBlocked) {
                (1..5).random()
            } else {
                (1..6).random()
            }

            val newCounters = oldCounters.toMutableList()

            if (currentColor != "RED" && blockedAttempts > 0) {
                newCounters[ruleIndex] =
                    if (oldCounter < blockedAttempts) oldCounter + 1 else 0
            }

            val oldConsecutiveSixes =
                (gameState["consecutiveSixes"] as? Number)?.toInt() ?: 0

            val newConsecutiveSixes =
                if (diceValue == 6) oldConsecutiveSixes + 1 else 0

            val thirdSixReached = newConsecutiveSixes >= 3

            val finishedColors =
                readStringSet(gameState["finishedPlayers"])

            val skipTurns = readIntMap(gameState["skipTurns"])

            val teamUpMode =
                gameSnapshot.getBoolean("teamUpMode") ?: false

            val newState = copyState(gameState)

            newState["diceBlockCounters"] = newCounters
            newState["lastActionBy"] = requestUid
            newState["lastActionRequestId"] = requestId
            newState["updatedAt"] = FieldValue.serverTimestamp()

            if (thirdSixReached) {

                val nextIndex = getNextPlayerIndex(
                    activeColors = activeColors,
                    currentIndex = currentPlayerIndex,
                    finishedColors = finishedColors,
                    teamUpMode = teamUpMode,
                    deactivatedColors = deactivatedColors,
                    skipTurns = skipTurns
                )

                newState["currentPlayerIndex"] = nextIndex
                newState["diceValue"] = 0
                newState["consecutiveSixes"] = 0
                newState["turnId"] =
                    ((gameState["turnId"] as? Number)?.toInt() ?: 0) + 1
                newState["skipTurns"] = skipTurns
                newState["lastAction"] = "THREE_SIXES_TURN_PASSED"
                newState["turnDeadlineAt"] = newTurnDeadline()

            } else {

                newState["diceValue"] = diceValue
                newState["consecutiveSixes"] = newConsecutiveSixes
                newState["lastAction"] = "DICE_ROLLED"

                // Pawn selection gets a fresh 15-second deadline.
                newState["turnDeadlineAt"] = newTurnDeadline()
            }

            transaction.update(
                gameRef,
                mapOf(
                    "gameState" to newState,
                    "gameStateUpdatedAt" to FieldValue.serverTimestamp()
                )
            )

            transaction.update(
                requestRef,
                mapOf(
                    "status" to "APPROVED",
                    "processedAt" to FieldValue.serverTimestamp()
                )
            )

            diceValue

        }.addOnSuccessListener { diceValue ->
            onSuccess(diceValue)
        }.addOnFailureListener { exception ->
            onError(exception)
        }
    }

    // ---------------------------------------------------------
    // PROCESS PAWN MOVE REQUEST
    // ---------------------------------------------------------

    fun processPawnMoveRequestAsHost(
        joinCode: String,
        hostUid: String,
        requestId: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val gameRef = firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())

        val requestRef = gameRef.collection("actionRequests")
            .document(requestId)

        firestore.runTransaction { transaction ->

            val gameSnapshot = transaction.get(gameRef)
            val requestSnapshot = transaction.get(requestRef)

            if (!gameSnapshot.exists()) {
                throw IllegalStateException("Game not found")
            }

            if (gameSnapshot.getString("hostUid") != hostUid) {
                throw IllegalStateException("Only host can process pawn moves")
            }

            if (gameSnapshot.getString("status") != "STARTED") {
                throw IllegalStateException("Game is not running")
            }

            if (!requestSnapshot.exists() ||
                requestSnapshot.getString("status") != "PENDING"
            ) {
                throw IllegalStateException("Request already processed")
            }

            if (requestSnapshot.getString("actionType") != "MOVE_PAWN") {
                throw IllegalStateException("Invalid action type")
            }

            val requestUid = requestSnapshot.getString("playerUid")
                ?: throw IllegalStateException("Player UID missing")

            val requestColor = requestSnapshot.getString("playerColor")
                ?: throw IllegalStateException("Player color missing")

            val actionData = requestSnapshot.get("actionData") as? Map<*, *>
                ?: throw IllegalStateException("Move data missing")

            val movingColor = actionData["movingColor"]?.toString()
                ?: throw IllegalStateException("Moving color missing")

            val pawnIndex = (actionData["pawnIndex"] as? Number)?.toInt()
                ?: throw IllegalStateException("Pawn index missing")

            if (pawnIndex !in 0..3) {
                throw IllegalStateException("Invalid pawn index")
            }

            val players = gameSnapshot.get("players") as? Map<*, *>
                ?: throw IllegalStateException("Player information missing")

            val assignedPlayer = players[requestUid] as? Map<*, *>
                ?: throw IllegalStateException("Player is not in this game")

            if (assignedPlayer["color"]?.toString() != requestColor) {
                throw IllegalStateException("Player color does not match assignment")
            }

            val playerCount =
                (gameSnapshot.getLong("playerCount") ?: 0L).toInt()

            val activeColors = getPlayerColors(playerCount)

            val gameState = gameSnapshot.get("gameState") as? Map<*, *>
                ?: throw IllegalStateException("Game state missing")

            val currentPlayerIndex =
                (gameState["currentPlayerIndex"] as? Number)?.toInt() ?: 0

            if (currentPlayerIndex !in activeColors.indices) {
                throw IllegalStateException("Invalid current player")
            }

            val currentColor = activeColors[currentPlayerIndex]

            if (requestColor != currentColor) {
                throw IllegalStateException("It is not this player's turn")
            }

            val turnId =
                (gameState["turnId"] as? Number)?.toInt() ?: 0

            val requestedTurnId =
                (actionData["turnId"] as? Number)?.toInt()

            if (requestedTurnId != null && requestedTurnId != turnId) {
                throw IllegalStateException("This move belongs to an old turn")
            }

            val diceValue =
                (gameState["diceValue"] as? Number)?.toInt() ?: 0

            if (diceValue !in 1..6) {
                throw IllegalStateException("Dice has not been rolled")
            }

            val requestedDice =
                (actionData["diceValue"] as? Number)?.toInt()

            if (requestedDice != null && requestedDice != diceValue) {
                throw IllegalStateException("Dice value does not match")
            }

            val teamUpMode =
                gameSnapshot.getBoolean("teamUpMode") ?: false

            val oldFinishedPlayers =
                (gameState["finishedPlayers"] as? List<*>)
                    ?.map { it.toString() }
                    ?.toMutableList()
                    ?: mutableListOf()


            val deactivatedColors = readStringSet(
                gameState["deactivatedColors"]
            )

            val skipTurns = readIntMap(
                gameState["skipTurns"]
            )

            val movingTeam = when (currentColor) {
                "RED", "YELLOW" -> listOf("RED", "YELLOW")
                "GREEN", "BLUE" -> listOf("GREEN", "BLUE")
                else -> emptyList()
            }

            val expectedMovingColor = if (
                teamUpMode && currentColor in oldFinishedPlayers
            ) {
                movingTeam.firstOrNull {
                    it != currentColor && it !in oldFinishedPlayers
                } ?: throw IllegalStateException("No available teammate")
            } else {
                currentColor
            }

            if (movingColor != expectedMovingColor) {
                throw IllegalStateException("Invalid pawn owner for this turn")
            }

            val positionsData = gameState["positions"] as? Map<*, *>
                ?: throw IllegalStateException("Pawn positions missing")

            val positions = mutableMapOf<String, MutableList<Int>>()

            ALL_COLORS.forEach { color ->

                val values = positionsData[color] as? List<*>
                    ?: listOf(-1, -1, -1, -1)

                if (values.size != 4) {
                    throw IllegalStateException("Invalid pawn positions")
                }

                positions[color] = values.map {
                    (it as? Number)?.toInt() ?: -1
                }.toMutableList()
            }


// ---------------------------------------------------------
// VALIDATE AUTOMATIC PAWN SELECTION
// ---------------------------------------------------------

            val movingPositions = positions[movingColor]
                ?: throw IllegalStateException("Moving player positions missing")

// Find all pawns that can legally move with this dice.
            val eligiblePawnIndexes = movingPositions.indices.filter { index ->

                val position = movingPositions[index]

                when {
                    position == -1 -> diceValue == 6

                    position in 0 until 56 ->
                        position + diceValue <= 56

                    else -> false
                }
            }

            var requiredAutomaticPawnIndex = -1

// ---------------------------------------------------------
// AUTOMATIC HOME PAWN
// ---------------------------------------------------------

            val homePawnIndex = movingPositions.indexOfFirst {
                it == -1
            }

            val finishedPawnCount = movingPositions.count {
                it == 56
            }

            val allPawnsAtHome = movingPositions.all {
                it == -1
            }

            val remainingPawnsOnlyHomeOrFinished =
                finishedPawnCount > 0 &&
                        movingPositions.all {
                            it == -1 || it == 56
                        }

            val shouldAutomaticallyBringOutHomePawn =
                diceValue == 6 &&
                        homePawnIndex != -1 &&
                        (
                                allPawnsAtHome ||
                                        remainingPawnsOnlyHomeOrFinished
                                )

            if (shouldAutomaticallyBringOutHomePawn) {

                requiredAutomaticPawnIndex = homePawnIndex
            }

// ---------------------------------------------------------
// AUTOMATIC DOUBLE PAWN MOVEMENT
// ---------------------------------------------------------

            if (requiredAutomaticPawnIndex == -1) {

                val boardPawnIndexes = movingPositions.indices.filter { index ->
                    movingPositions[index] in 0 until 56
                }

                if (boardPawnIndexes.size == 2) {

                    val firstIndex = boardPawnIndexes[0]
                    val secondIndex = boardPawnIndexes[1]

                    val bothPawnsAtSamePosition =
                        movingPositions[firstIndex] ==
                                movingPositions[secondIndex]

                    val otherPawnsAreHomeOrFinished =
                        movingPositions.indices
                            .filter { it !in boardPawnIndexes }
                            .all { index ->
                                movingPositions[index] == -1 ||
                                        movingPositions[index] == 56
                            }

                    if (
                        bothPawnsAtSamePosition &&
                        otherPawnsAreHomeOrFinished
                    ) {

                        requiredAutomaticPawnIndex =
                            eligiblePawnIndexes.firstOrNull {
                                it == firstIndex || it == secondIndex
                            } ?: -1
                    }
                }
            }

// ---------------------------------------------------------
// AUTOMATIC SINGLE ELIGIBLE PAWN
// ---------------------------------------------------------

            if (
                requiredAutomaticPawnIndex == -1 &&
                eligiblePawnIndexes.size == 1
            ) {
                requiredAutomaticPawnIndex =
                    eligiblePawnIndexes.first()
            }

// Reject a different pawn if automatic movement is required.
            if (
                requiredAutomaticPawnIndex != -1 &&
                pawnIndex != requiredAutomaticPawnIndex
            ) {
                throw IllegalStateException(
                    "This pawn must be selected automatically"
                )
            }

            val oldPosition = positions[movingColor]!![pawnIndex]

            if (oldPosition == 56 || oldPosition !in -1..56) {
                throw IllegalStateException("This pawn cannot move")
            }

            val newPosition = if (oldPosition == -1) {
                if (diceValue != 6) {
                    throw IllegalStateException(
                        "A six is required to open this pawn"
                    )
                }
                0
            } else {
                if (oldPosition + diceValue > 56) {
                    throw IllegalStateException(
                        "Pawn cannot reach finish with this dice"
                    )
                }
                oldPosition + diceValue
            }

            val eligible = oldPosition == -1 && diceValue == 6 ||
                    oldPosition in 0..55 &&
                    oldPosition + diceValue <= 56

            if (!eligible) {
                throw IllegalStateException("Pawn is not eligible to move")
            }

            positions[movingColor]!![pawnIndex] = newPosition

            val prankRules =
                gameSnapshot.get("prankRules") as? Map<*, *>
                    ?: emptyMap<Any, Any>()

            fun booleanRules(key: String): List<Boolean> {
                return (prankRules[key] as? List<*>)
                    ?.map { it as? Boolean ?: false }
                    ?: List(playerCount) { false }
            }

            val blockSixRules = booleanRules("blockSixRules")
            val blockCaptureRules = booleanRules("blockCaptureRules")
            val blockFinishRules = booleanRules("blockFinishRules")

            val deactivateHostCaptureRules =
                booleanRules("deactivateHostCaptureRules")

            val disableSafeCellsRules =
                booleanRules("disableSafeCellsRules")

            val ruleIndex = currentPlayerIndex

            // CAPTURE
            val capturedColors = mutableSetOf<String>()
            val capturedPawnIndexes =
                mutableMapOf<String, MutableList<Int>>()

            var capturedThisMove = false

            if (newPosition in 0..50) {

                val startOffsets = mapOf(
                    "RED" to 0,
                    "GREEN" to 13,
                    "YELLOW" to 26,
                    "BLUE" to 39
                )

                val safeCells =
                    setOf(0, 8, 13, 21, 26, 34, 39, 47)

                val movingGlobalCell =
                    ((startOffsets[movingColor] ?: 0) + newPosition) % 52

                val enemyColors = if (teamUpMode) {
                    ALL_COLORS.filter { it !in movingTeam }
                } else {
                    ALL_COLORS.filter { it != movingColor }
                }

                val enemyPawnsAtCell =
                    mutableListOf<Pair<String, Int>>()

                enemyColors.forEach { enemyColor ->

                    positions[enemyColor]!!.forEachIndexed {
                            index, position ->

                        if (position in 0..50) {

                            val enemyGlobalCell =
                                ((startOffsets[enemyColor] ?: 0) +
                                        position) % 52

                            if (enemyGlobalCell == movingGlobalCell) {
                                enemyPawnsAtCell.add(enemyColor to index)
                            }
                        }
                    }
                }

                val friendlyPawnsAtCell = if (teamUpMode) {
                    movingTeam.sumOf { color ->
                        positions[color]!!.count { position ->
                            if (position !in 0..50) {
                                false
                            } else {
                                ((startOffsets[color] ?: 0) +
                                        position) % 52 == movingGlobalCell
                            }
                        }
                    }
                } else {
                    1
                }

                val canCaptureGroup = if (teamUpMode) {
                    enemyPawnsAtCell.size == 1 ||
                            (enemyPawnsAtCell.size >= 2 &&
                                    friendlyPawnsAtCell >= 2)
                } else {
                    enemyPawnsAtCell.size == 1
                }

                if (enemyPawnsAtCell.isNotEmpty() && canCaptureGroup) {

                    enemyPawnsAtCell.forEach { (enemyColor, enemyIndex) ->

                        val enemyRuleIndex =
                            activeColors.indexOf(enemyColor)

                        val hostCaptureBlocked =
                            enemyColor == "RED" &&
                                    movingColor != "RED" &&
                                    deactivateHostCaptureRules
                                        .getOrElse(ruleIndex) { false }

                        val safeCellBlocked =
                            safeCells.contains(movingGlobalCell) &&
                                    !disableSafeCellsRules
                                        .getOrElse(enemyRuleIndex) { false }

                        if (!hostCaptureBlocked && !safeCellBlocked) {

                            positions[enemyColor]!![enemyIndex] = -1
                            capturedColors.add(enemyColor)

                            capturedPawnIndexes
                                .getOrPut(enemyColor) { mutableListOf() }
                                .add(enemyIndex)

                            capturedThisMove = true
                        }
                    }
                }
            }

            // FINISHED PLAYERS
            val reachedFinish = newPosition == 56

            val newlyFinished =
                positions[movingColor]!!.all { it == 56 }

            if (newlyFinished &&
                movingColor !in oldFinishedPlayers
            ) {
                oldFinishedPlayers.add(movingColor)
            }

            // GAME OVER
            val teamOne = listOf("RED", "YELLOW")
            val teamTwo = listOf("GREEN", "BLUE")

            val teamOneWon = teamUpMode &&
                    teamOne.all { color ->
                        positions[color]!!.all { it == 56 }
                    }

            val teamTwoWon = teamUpMode &&
                    teamTwo.all { color ->
                        positions[color]!!.all { it == 56 }
                    }

            val gameOver = if (teamUpMode) {
                teamOneWon || teamTwoWon
            } else {
                oldFinishedPlayers.size >= playerCount - 1
            }

            // EXTRA TURN RULES
            val extraForSix = diceValue == 6 &&
                    !blockSixRules.getOrElse(ruleIndex) { false }

            val extraForCapture = capturedThisMove &&
                    !blockCaptureRules.getOrElse(ruleIndex) { false }

            val extraForFinish = reachedFinish &&
                    !blockFinishRules.getOrElse(ruleIndex) { false }

            val getsExtraTurn =
                extraForSix || extraForCapture || extraForFinish

            // NEXT PLAYER
            var nextPlayerIndex = currentPlayerIndex

            if (!gameOver && !getsExtraTurn) {
                nextPlayerIndex = getNextPlayerIndex(
                    activeColors = activeColors,
                    currentIndex = currentPlayerIndex,
                    finishedColors = oldFinishedPlayers.toSet(),
                    teamUpMode = teamUpMode,
                    deactivatedColors = deactivatedColors,
                    skipTurns = skipTurns
                )
            }

            val nextTurnId = turnId + 1

            val newState = copyState(gameState)

            newState["positions"] =
                positions.mapValues { it.value.toList() }

            newState["finishedPlayers"] = oldFinishedPlayers
            newState["currentPlayerIndex"] = nextPlayerIndex
            newState["diceValue"] = 0
            newState["turnId"] = nextTurnId

            newState["lastAction"] = "PAWN_MOVED"
            newState["lastActionBy"] = requestUid
            newState["lastActionRequestId"] = requestId
            newState["lastMovedColor"] = movingColor
            newState["lastMovedPawnIndex"] = pawnIndex
            newState["lastMoveCaptured"] = capturedThisMove
            newState["capturedColors"] = capturedColors.toList()

            newState["capturedPawnIndexes"] =
                capturedPawnIndexes.mapValues { it.value.toList() }

            newState["skipTurns"] = skipTurns
            newState["isGameOver"] = gameOver
            newState["updatedAt"] = FieldValue.serverTimestamp()

            // A fresh timer is started for the next dice roll.
            newState["turnDeadlineAt"] = newTurnDeadline()

            transaction.update(
                gameRef,
                mapOf(
                    "gameState" to newState,
                    "gameStateUpdatedAt" to FieldValue.serverTimestamp()
                )
            )

            transaction.update(
                requestRef,
                mapOf(
                    "status" to "APPROVED",
                    "processedAt" to FieldValue.serverTimestamp()
                )
            )

            true

        }.addOnSuccessListener {
            onSuccess()
        }.addOnFailureListener { exception ->
            onError(exception)
        }
    }

    // ---------------------------------------------------------
    // PROCESS PASS TURN REQUEST
    // ---------------------------------------------------------

    fun processPassTurnRequestAsHost(
        joinCode: String,
        hostUid: String,
        requestId: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val gameRef = firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())

        val requestRef = gameRef.collection("actionRequests")
            .document(requestId)

        firestore.runTransaction { transaction ->

            val game = transaction.get(gameRef)
            val request = transaction.get(requestRef)

            if (!game.exists()) {
                throw IllegalStateException("Game not found")
            }

            if (game.getString("hostUid") != hostUid) {
                throw IllegalStateException("Only host can process turn pass")
            }

            if (game.getString("status") != "STARTED") {
                throw IllegalStateException("Game is not running")
            }

            if (!request.exists() ||
                request.getString("status") != "PENDING"
            ) {
                throw IllegalStateException("Request already processed")
            }

            if (request.getString("actionType") != "PASS_TURN") {
                throw IllegalStateException("Invalid action type")
            }

            val uid = request.getString("playerUid")
                ?: throw IllegalStateException("Player UID missing")

            val color = request.getString("playerColor")
                ?: throw IllegalStateException("Player color missing")

            val players = game.get("players") as? Map<*, *>
                ?: throw IllegalStateException("Players missing")

            val assignedPlayer = players[uid] as? Map<*, *>
                ?: throw IllegalStateException("Player not found")

            if (assignedPlayer["color"]?.toString() != color) {
                throw IllegalStateException("Player color mismatch")
            }

            val playerCount =
                (game.getLong("playerCount") ?: 0L).toInt()

            val activeColors = getPlayerColors(playerCount)

            val state = game.get("gameState") as? Map<*, *>
                ?: throw IllegalStateException("Game state missing")

            val currentIndex =
                (state["currentPlayerIndex"] as? Number)?.toInt() ?: 0

            if (currentIndex !in activeColors.indices ||
                activeColors[currentIndex] != color
            ) {
                throw IllegalStateException("It is not this player's turn")
            }

            val diceValue =
                (state["diceValue"] as? Number)?.toInt() ?: 0

            val requestedDice =
                ((request.get("actionData") as? Map<*, *>)
                    ?.get("diceValue") as? Number)?.toInt()

            if (diceValue !in 1..6 || requestedDice != diceValue) {
                throw IllegalStateException("Dice value mismatch")
            }

            val teamUp =
                game.getBoolean("teamUpMode") ?: false

            val finished = readStringSet(state["finishedPlayers"])

            val movingColor = if (teamUp && color in finished) {
                when (color) {
                    "RED", "YELLOW" -> listOf("RED", "YELLOW")
                    else -> listOf("GREEN", "BLUE")
                }.firstOrNull {
                    it != color && it !in finished
                } ?: color
            } else {
                color
            }

            val allPositions = state["positions"] as? Map<*, *>
                ?: throw IllegalStateException("Positions missing")

            val pawnPositions = allPositions[movingColor] as? List<*>
                ?: throw IllegalStateException("Pawn positions missing")

            val hasEligiblePawn = pawnPositions.any { rawPosition ->

                val position =
                    (rawPosition as? Number)?.toInt() ?: -1

                when {
                    position == -1 -> diceValue == 6
                    position in 0..55 ->
                        position + diceValue <= 56
                    else -> false
                }
            }

            if (hasEligiblePawn) {
                throw IllegalStateException("A pawn can still move")
            }

            val skipTurns = readIntMap(state["skipTurns"])
            val deactivatedColors =
                readStringSet(state["deactivatedColors"])

            val nextIndex = getNextPlayerIndex(
                activeColors = activeColors,
                currentIndex = currentIndex,
                finishedColors = finished,
                teamUpMode = teamUp,
                deactivatedColors = deactivatedColors,
                skipTurns = skipTurns
            )

            val newState = copyState(state)

            val oldTurnId =
                (state["turnId"] as? Number)?.toInt() ?: 0

            newState["currentPlayerIndex"] = nextIndex
            newState["diceValue"] = 0
            newState["consecutiveSixes"] = 0
            newState["turnId"] = oldTurnId + 1
            newState["skipTurns"] = skipTurns
            newState["lastAction"] = "TURN_PASSED"
            newState["lastActionBy"] = uid
            newState["lastActionRequestId"] = requestId
            newState["turnDeadlineAt"] = newTurnDeadline()
            newState["updatedAt"] = FieldValue.serverTimestamp()

            transaction.update(
                gameRef,
                mapOf(
                    "gameState" to newState,
                    "gameStateUpdatedAt" to FieldValue.serverTimestamp()
                )
            )

            transaction.update(
                requestRef,
                mapOf(
                    "status" to "APPROVED",
                    "processedAt" to FieldValue.serverTimestamp()
                )
            )

            true

        }.addOnSuccessListener {
            onSuccess()
        }.addOnFailureListener {
            onError(it)
        }
    }

    // PROCESS 15-SECOND TURN TIMEOUT
    fun processTurnTimeoutAsHost(
        joinCode: String,
        hostUid: String,
        expectedTurnId: Int,
        expectedPlayerIndex: Int,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val gameRef = firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())

        firestore.runTransaction { transaction ->

            val snapshot = transaction.get(gameRef)

            if (!snapshot.exists()) {
                throw IllegalStateException("Game not found")
            }

            if (snapshot.getString("hostUid") != hostUid) {
                throw IllegalStateException("Only host can process timeout")
            }

            if (snapshot.getString("status") != "STARTED") {
                throw IllegalStateException("Game is not running")
            }

            val state = snapshot.get("gameState") as? Map<*, *>
                ?: throw IllegalStateException("Game state missing")

            val turnId =
                (state["turnId"] as? Number)?.toInt() ?: 0

            val currentIndex =
                (state["currentPlayerIndex"] as? Number)?.toInt() ?: 0

            val diceValue =
                (state["diceValue"] as? Number)?.toInt() ?: 0

            if (state["isGameOver"] as? Boolean == true) {
                throw IllegalStateException("Game is already over")
            }

            if (turnId != expectedTurnId ||
                currentIndex != expectedPlayerIndex ||
                diceValue != 0
            ) {
                throw IllegalStateException("Old timeout ignored")
            }

            val deadline = state["turnDeadlineAt"] as? Timestamp
                ?: throw IllegalStateException("Turn deadline missing")

            if (Timestamp.now().toDate().time <
                deadline.toDate().time
            ) {
                throw IllegalStateException("Turn has not expired")
            }

            val playerCount =
                (snapshot.getLong("playerCount") ?: 0L).toInt()

            val colors = getPlayerColors(playerCount)

            if (currentIndex !in colors.indices) {
                throw IllegalStateException("Invalid current player")
            }

            val currentColor = colors[currentIndex]

            val players = snapshot.get("players") as? Map<*, *>
                ?: throw IllegalStateException("Players missing")

            val playerUid = getPlayerUidForColor(players, currentColor)
                ?: throw IllegalStateException("Current player not found")

            val missCounts = readIntMap(state["missCounts"])
            val remainingLives = readIntMap(state["remainingLives"])
            val skipTurns = readIntMap(state["skipTurns"])

            val misses = (missCounts[currentColor] ?: 0) + 1
            missCounts[currentColor] = misses

            val updatedPlayers = players.entries.associate { entry ->

                entry.key.toString() to (
                        (entry.value as? Map<*, *>)
                            ?.entries
                            ?.associate { field ->
                                field.key.toString() to field.value
                            }
                            ?.toMutableMap()
                            ?: mutableMapOf()
                        )

            }.toMutableMap()

            val playerData = updatedPlayers[playerUid]
                ?: throw IllegalStateException("Player data missing")

            var deactivated = false
            when (misses) {
                // First miss: 2 lives remain.
                1 -> {
                    remainingLives[currentColor] = 2
                    playerData["warningShown"] = false
                }

                // Second miss: 1 life remains; skip next own turn.
                2 -> {
                    remainingLives[currentColor] = 1
                    skipTurns[currentColor] = 1
                }

                // Third miss: warning only; 1 life still remains.
                3 -> {
                    remainingLives[currentColor] = 1
                    playerData["warningShown"] = true
                }

                // Fourth miss: deactivate player.
                else -> {
                    remainingLives[currentColor] = 0
                    playerData["isActive"] = false
                    deactivated = true
                }
            }

            updatedPlayers[playerUid] = playerData

            val deactivatedColors =
                readStringSet(state["deactivatedColors"])

            if (deactivated) {
                deactivatedColors.add(currentColor)
            }

            val remainingActiveColors =
                getActiveColors(colors, deactivatedColors)

            val newState = copyState(state)

            newState["missCounts"] = missCounts
            newState["remainingLives"] = remainingLives
            newState["skipTurns"] = skipTurns
            newState["deactivatedColors"] =
                deactivatedColors.toList()

            newState["diceValue"] = 0
            newState["consecutiveSixes"] = 0

            newState["lastMissedColor"] = currentColor
            newState["lastMissCount"] = misses
            newState["lastTimeoutTurnId"] = turnId
            newState["lastMissedPlayerUid"] = playerUid

            newState["lastAction"] = when {
                deactivated -> "PLAYER_DEACTIVATED"
                misses == 3 -> "TIMEOUT_WARNING"
                else -> "TURN_TIMEOUT"
            }

            newState["turnId"] = turnId + 1
            newState["updatedAt"] = FieldValue.serverTimestamp()

            val isTeamUpMode =
                snapshot.getBoolean("teamUpMode") ?: false

            val teamOne = setOf("RED", "YELLOW")
            val teamTwo = setOf("GREEN", "BLUE")

            val teamOneStillActive = colors.any {
                it in teamOne && it !in deactivatedColors
            }

            val teamTwoStillActive = colors.any {
                it in teamTwo && it !in deactivatedColors
            }

            val gameHasWinner = if (isTeamUpMode) {
                !teamOneStillActive || !teamTwoStillActive
            } else {
                remainingActiveColors.size <= 1
            }

            if (gameHasWinner) {

                newState["isGameOver"] = true

                if (isTeamUpMode) {
                    val winningTeam = when {
                        teamOneStillActive && !teamTwoStillActive ->
                            "RED_YELLOW"

                        teamTwoStillActive && !teamOneStillActive ->
                            "GREEN_BLUE"

                        else -> ""
                    }

                    newState["winnerTeam"] = winningTeam

                    newState["winnerColor"] = when (winningTeam) {
                        "RED_YELLOW" -> remainingActiveColors.firstOrNull {
                            it in teamOne
                        } ?: ""

                        "GREEN_BLUE" -> remainingActiveColors.firstOrNull {
                            it in teamTwo
                        } ?: ""

                        else -> ""
                    }
                } else {
                    newState["winnerColor"] =
                        remainingActiveColors.firstOrNull() ?: ""
                }

                newState["turnDeadlineAt"] = deadline

            } else {

                val finishedColors =
                    readStringSet(state["finishedPlayers"])

                val nextIndex = getNextPlayerIndex(
                    activeColors = colors,
                    currentIndex = currentIndex,
                    finishedColors = finishedColors,
                    teamUpMode =
                        snapshot.getBoolean("teamUpMode") ?: false,
                    deactivatedColors = deactivatedColors,
                    skipTurns = skipTurns
                )

                newState["currentPlayerIndex"] = nextIndex
                newState["skipTurns"] = skipTurns
                newState["turnDeadlineAt"] = newTurnDeadline()
            }

            transaction.update(
                gameRef,
                mapOf(
                    "players" to updatedPlayers,
                    "gameState" to newState,
                    "gameStateUpdatedAt" to FieldValue.serverTimestamp()
                )
            )

            true

        }.addOnSuccessListener {
            onSuccess()
        }.addOnFailureListener { exception ->
            onError(exception)
        }
    }


// ---------------------------------------------------------
// PLAYER LEAVES ONLINE GAME
// ---------------------------------------------------------

    fun leaveGame(
        joinCode: String,
        playerUid: String,
        onSuccess: (Boolean) -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (playerUid.isBlank()) {
            onError(IllegalArgumentException("Player UID is missing"))
            return
        }

        val gameRef = firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())

        firestore.runTransaction { transaction ->

            val snapshot = transaction.get(gameRef)

            if (!snapshot.exists()) {
                throw IllegalStateException("Game not found")
            }

            if (snapshot.getString("status") != "STARTED") {
                throw IllegalStateException("Game is not running")
            }

            val players = snapshot.get("players") as? Map<*, *>
                ?: throw IllegalStateException("Players missing")

            val rawPlayer = players[playerUid] as? Map<*, *>
                ?: throw IllegalStateException("Player not found")

            val color = rawPlayer["color"]?.toString()?.uppercase()
                ?: throw IllegalStateException("Player color missing")

            val playerCount =
                (snapshot.getLong("playerCount") ?: 0L).toInt()

            val colors = getPlayerColors(playerCount)

            if (color !in colors) {
                throw IllegalStateException("Invalid player color")
            }

            val state = snapshot.get("gameState") as? Map<*, *>
                ?: throw IllegalStateException("Game state missing")

            val oldDeactivated = readStringSet(
                state["deactivatedColors"]
            )

            // Already left: do not process again.
            if (color in oldDeactivated) {
                return@runTransaction (
                        state["isGameOver"] as? Boolean ?: false
                        )
            }

            // Copy player data.
            val updatedPlayers = players.entries.associate { entry ->

                entry.key.toString() to (
                        (entry.value as? Map<*, *>)
                            ?.entries
                            ?.associate { field ->
                                field.key.toString() to field.value
                            }
                            ?.toMutableMap()
                            ?: mutableMapOf()
                        )

            }.toMutableMap()

            val playerData = updatedPlayers[playerUid]
                ?: throw IllegalStateException("Player data missing")

            playerData["isActive"] = false
            playerData["hasLeft"] = true
            playerData["leftAt"] = FieldValue.serverTimestamp()

            updatedPlayers[playerUid] = playerData

            val deactivatedColors = oldDeactivated.apply {
                add(color)
            }

            val activeColors = getActiveColors(
                colors,
                deactivatedColors
            )

            val teamUpMode =
                snapshot.getBoolean("teamUpMode") ?: false

            val teamOne = setOf("RED", "YELLOW")
            val teamTwo = setOf("GREEN", "BLUE")

            val teamOneActive = activeColors.any { it in teamOne }
            val teamTwoActive = activeColors.any { it in teamTwo }

            val gameOver = if (teamUpMode) {
                !teamOneActive || !teamTwoActive
            } else {
                activeColors.size <= 1
            }

            val newState = copyState(state)

            newState["deactivatedColors"] =
                deactivatedColors.toList()

            newState["lastAction"] = "PLAYER_LEFT"
            newState["lastLeftColor"] = color
            newState["lastLeftPlayerUid"] = playerUid
            newState["lastActionBy"] = playerUid
            newState["isGameOver"] = gameOver
            newState["updatedAt"] = FieldValue.serverTimestamp()

            if (gameOver) {

                if (teamUpMode) {

                    val winningTeam = when {
                        teamOneActive && !teamTwoActive -> "RED_YELLOW"
                        teamTwoActive && !teamOneActive -> "GREEN_BLUE"
                        else -> ""
                    }

                    newState["winnerTeam"] = winningTeam

                    newState["winnerColor"] = when (winningTeam) {
                        "RED_YELLOW" ->
                            activeColors.firstOrNull { it in teamOne } ?: ""

                        "GREEN_BLUE" ->
                            activeColors.firstOrNull { it in teamTwo } ?: ""

                        else -> ""
                    }

                } else {

                    newState["winnerColor"] =
                        activeColors.firstOrNull() ?: ""
                }

            } else {

                val currentIndex =
                    (state["currentPlayerIndex"] as? Number)?.toInt() ?: 0

                if (currentIndex !in colors.indices) {
                    throw IllegalStateException("Invalid current player index")
                }

                val currentColor = colors[currentIndex]

                // If the leaving player owns the current turn,
                // move immediately to the next eligible player.
                if (currentColor in deactivatedColors) {

                    val finishedColors =
                        readStringSet(state["finishedPlayers"])

                    val skipTurns = readIntMap(state["skipTurns"])

                    val nextIndex = getNextPlayerIndex(
                        activeColors = colors,
                        currentIndex = currentIndex,
                        finishedColors = finishedColors,
                        teamUpMode = teamUpMode,
                        deactivatedColors = deactivatedColors,
                        skipTurns = skipTurns
                    )

                    newState["currentPlayerIndex"] = nextIndex
                    newState["skipTurns"] = skipTurns
                    newState["diceValue"] = 0
                    newState["consecutiveSixes"] = 0
                    newState["turnId"] =
                        ((state["turnId"] as? Number)?.toInt() ?: 0) + 1

                    newState["turnDeadlineAt"] = newTurnDeadline()
                }
            }

            transaction.update(
                gameRef,
                mapOf(
                    "players" to updatedPlayers,
                    "gameState" to newState,
                    "gameStateUpdatedAt" to FieldValue.serverTimestamp()
                )
            )
            gameOver

        }.addOnSuccessListener { gameOver ->
            onSuccess(gameOver)
        }.addOnFailureListener { exception ->
            Log.e("ONLINE_LEAVE", "Player leave failed", exception)
            onError(exception)
        }
    }

    // ---------------------------------------------------------
    // UPDATE ACTION REQUEST STATUS
    // ---------------------------------------------------------

    fun updateActionRequestStatus(
        joinCode: String,
        requestId: String,
        status: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (status !in listOf("APPROVED", "REJECTED")) {
            onError(IllegalArgumentException("Invalid request status"))
            return
        }

        val actionRef = firestore.collection(COLLECTION_NAME)
            .document(joinCode.trim().uppercase())
            .collection("actionRequests")
            .document(requestId)

        actionRef.update(
            mapOf(
                "status" to status,
                "processedAt" to FieldValue.serverTimestamp()
            )
        ).addOnSuccessListener {
            onSuccess()
        }.addOnFailureListener {
            onError(it)
        }
    }
}
