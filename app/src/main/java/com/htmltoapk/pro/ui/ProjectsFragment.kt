package com.htmltoapk.pro.ui

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.htmltoapk.pro.R
import com.htmltoapk.pro.data.Project
import com.htmltoapk.pro.data.ProjectStore

class ProjectsFragment : Fragment(R.layout.fragment_projects) {

    private lateinit var store: ProjectStore
    private lateinit var adapter: ProjectAdapter
    private lateinit var empty: TextView

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        store = ProjectStore(requireContext())
        empty = v.findViewById(R.id.emptyText)
        adapter = ProjectAdapter { showActions(it) }
        v.findViewById<RecyclerView>(R.id.recycler).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@ProjectsFragment.adapter
        }
        v.findViewById<Button>(R.id.btnNewProject).apply {
            glassPress()
            setOnClickListener {
                requireContext().askText("Nama project") { name ->
                    if (name.isNotBlank()) requireContext().openEditor(store.createFromTemplate(name, "Blank").id)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        val list = store.list()
        adapter.submit(list)
        empty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showActions(p: Project) {
        val ctx = requireContext()
        val items = arrayOf("Buka editor", "Preview", "Ganti nama", "Duplicate", "Export ZIP", "Hapus")
        AlertDialog.Builder(ctx)
            .setTitle(p.name)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> ctx.openEditor(p.id)
                    1 -> ctx.openPreview(p.id)
                    2 -> ctx.askText("Nama baru", p.name) { name ->
                        if (name.isNotBlank()) {
                            store.rename(p, name)
                            reload()
                        }
                    }
                    3 -> {
                        store.duplicate(p)
                        reload()
                    }
                    4 -> ctx.shareFile(store.exportZip(p), "application/zip")
                    5 -> AlertDialog.Builder(ctx)
                        .setTitle("Hapus ${p.name}?")
                        .setMessage("Project dan semua filenya akan dihapus permanen.")
                        .setPositiveButton("Hapus") { _, _ ->
                            store.delete(p)
                            reload()
                        }
                        .setNegativeButton("Batal", null)
                        .show()
                }
            }
            .show()
    }

    private class ProjectAdapter(private val onClick: (Project) -> Unit) :
        RecyclerView.Adapter<ProjectAdapter.VH>() {

        private var items: List<Project> = emptyList()

        fun submit(list: List<Project>) {
            items = list
            notifyDataSetChanged()
        }

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val name: TextView = v.findViewById(R.id.itemName)
            val meta: TextView = v.findViewById(R.id.itemMeta)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_project, parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val p = items[position]
            holder.name.text = p.name
            holder.meta.text = "Diubah ${fmtDate(p.updatedAt)} • ${kb(p.sizeBytes())}"
            holder.itemView.glassPress()
            holder.itemView.setOnClickListener { onClick(p) }
        }

        override fun getItemCount(): Int = items.size
    }
}
