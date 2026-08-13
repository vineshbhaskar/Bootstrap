package com.beatx.bootstrap

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.switchmaterial.SwitchMaterial

class AppToggleAdapter(
    private val apps: List<AppInfo>,
    private val isChecked: (AppInfo) -> Boolean,
    private val onToggle: (AppInfo, Boolean) -> Unit,
) : RecyclerView.Adapter<AppToggleAdapter.VH>() {

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.toggleAppIcon)
        val label: TextView = view.findViewById(R.id.toggleAppLabel)
        val switch: SwitchMaterial = view.findViewById(R.id.toggleSwitch)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_app_toggle, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val app = apps[position]
        holder.icon.setImageDrawable(app.icon)
        holder.label.text = app.label
        // Set without triggering the listener to avoid feedback loop.
        holder.switch.setOnCheckedChangeListener(null)
        holder.switch.isChecked = isChecked(app)
        holder.switch.setOnCheckedChangeListener { _, checked -> onToggle(app, checked) }
    }

    override fun getItemCount() = apps.size
}
