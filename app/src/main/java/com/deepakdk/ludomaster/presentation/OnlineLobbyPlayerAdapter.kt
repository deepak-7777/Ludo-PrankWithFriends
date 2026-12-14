package com.deepakdk.ludomaster.presentation

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.deepakdk.ludomaster.R

data class OnlineLobbyPlayer(
    val uid: String,
    val name: String,
    val color: String,
    val role: String,
    val joinedOrder: Int,
    val isConnected: Boolean = false
)

class OnlineLobbyPlayerAdapter :
    RecyclerView.Adapter<OnlineLobbyPlayerAdapter.PlayerViewHolder>() {

    private val players = mutableListOf<OnlineLobbyPlayer>()

    fun submitPlayers(newPlayers: List<OnlineLobbyPlayer>) {
        players.clear()
        players.addAll(newPlayers.sortedBy { it.joinedOrder })
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): PlayerViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_online_lobby_player, parent, false)

        return PlayerViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: PlayerViewHolder,
        position: Int
    ) {
        holder.bind(players[position])
    }

    override fun getItemCount(): Int = players.size

    class PlayerViewHolder(itemView: View) :
        RecyclerView.ViewHolder(itemView) {

        private val imgPawn: ImageView =
            itemView.findViewById(R.id.imgPlayerPawn)

        private val txtName: TextView =
            itemView.findViewById(R.id.txtPlayerName)

        private val txtRole: TextView =
            itemView.findViewById(R.id.txtPlayerRole)

        private val txtStatus: TextView =
            itemView.findViewById(R.id.txtPlayerStatus)

        fun bind(player: OnlineLobbyPlayer) {

            txtName.text = player.name

            txtRole.text = if (player.role == "HOST") {
                "HOST"
            } else {
                "PLAYER"
            }

            if (player.isConnected) {
                txtStatus.text = "JOINED"
                txtStatus.alpha = 1f
            } else {
                txtStatus.text = "LEFT"
                txtStatus.alpha = 0.6f
            }

            val pawnRes = when (player.color.uppercase()) {
                "RED" -> R.drawable.pawn_red
                "GREEN" -> R.drawable.pawn_green
                "YELLOW" -> R.drawable.pawn_yellow
                "BLUE" -> R.drawable.pawn_blue
                else -> R.drawable.pawn_red
            }

            imgPawn.setImageResource(pawnRes)
        }
    }
}
