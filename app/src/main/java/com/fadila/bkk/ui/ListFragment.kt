package com.fadila.bkk.ui

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.fadila.bkk.R
import com.fadila.bkk.data.Berita
import com.fadila.bkk.data.Lowongan
import com.fadila.bkk.data.Perusahaan
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

abstract class ListFragment<T> : Fragment(R.layout.fragment_list) {
    abstract val vm: PagedViewModel<T>
    abstract fun createAdapter(): ListAdapter<T, *>

    @get:StringRes
    abstract val searchHint: Int
    open val tipeFilter: List<String> = emptyList()
    open val locationFilterEnabled = false
    open fun locationOf(item: T): String? = null
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {

        val searchLayout = view.findViewById<TextInputLayout>(R.id.searchLayout)
        val etSearch = view.findViewById<TextInputEditText>(R.id.etSearch)
        val filterScroll = view.findViewById<HorizontalScrollView>(
            R.id.filterScroll
        )

        val locationScroll = view.findViewById<HorizontalScrollView>(
            R.id.locationFilterScroll
        )

        val chipGroup = view.findViewById<ChipGroup>(
            R.id.chipGroup
        )

        val locationChipGroup = view.findViewById<ChipGroup>(
            R.id.locationChipGroup
        )

        view.findViewById<HorizontalScrollView>(
            R.id.locationFilterScroll
        )

        view.findViewById<ChipGroup>(
            R.id.locationChipGroup
        )
        var selectedLocation: String? = null
        val swipe = view.findViewById<SwipeRefreshLayout>(R.id.swipe)
        val recycler = view.findViewById<RecyclerView>(R.id.recycler)
        val stateView = view.findViewById<View>(R.id.stateView)
        val tvState = view.findViewById<TextView>(R.id.tvState)
        val btnRetry = view.findViewById<Button>(R.id.btnRetry)
        val progressMore = view.findViewById<LinearProgressIndicator>(R.id.progressMore)
        val adapter = createAdapter()
        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter

        fun applyLocationFilter(items: List<T>) {
            val hasil = if (selectedLocation == null) {
                items
            } else {
                items.filter {
                    locationOf(it)?.equals(
                        selectedLocation,
                        ignoreCase = true
                    ) == true
                }
            }

            adapter.submitList(hasil)
        }


        fun updateLocationFilter(items: List<T>) {
            if (!locationFilterEnabled) return

            val locations = items.mapNotNull {
                locationOf(it)?.trim()?.takeIf { lokasi ->
                    lokasi.isNotEmpty()
                }
            }.distinctBy {
                it.lowercase()
            }.sorted()

            val options = listOf("Semua Lokasi") + locations

            if (selectedLocation != null &&
                locations.none {
                    it.equals(selectedLocation, ignoreCase = true)
                }
            ) {
                selectedLocation = null
            }

            locationChipGroup.setOnCheckedStateChangeListener(null)
            locationChipGroup.removeAllViews()

            options.forEachIndexed { index, nama ->

                val chip = Chip(requireContext()).apply {
                    id = View.generateViewId()
                    text = nama
                    isCheckable = true
                }

                locationChipGroup.addView(chip)

                if ((index == 0 && selectedLocation == null) ||
                    nama.equals(selectedLocation, ignoreCase = true)
                ) {
                    locationChipGroup.check(chip.id)
                }
            }

            locationScroll.isVisible = true

            locationChipGroup.setOnCheckedStateChangeListener { group, ids ->
                val id = ids.firstOrNull()
                    ?: return@setOnCheckedStateChangeListener

                val nama = group.findViewById<Chip>(id).text.toString()

                selectedLocation = if (nama == "Semua Lokasi") {
                    null
                } else {
                    nama
                }

                applyLocationFilter(items)
            }
        }

        searchLayout.hint = getString(searchHint)
        etSearch.setText(vm.query)
        etSearch.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                vm.query = v.text?.toString()
                vm.refresh(clear = true)
                val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as
                        InputMethodManager
                imm.hideSoftInputFromWindow(v.windowToken, 0)
                true
            } else false
        }
        etSearch.doAfterTextChanged { text ->
            if (text.isNullOrEmpty() && !vm.query.isNullOrEmpty()) {
                vm.query = null
                vm.refresh(clear = true)
            }
        }

        if (tipeFilter.isNotEmpty()) {
            filterScroll.isVisible = true
            tipeFilter.forEachIndexed { index, nama ->
                val chip = layoutInflater.inflate(R.layout.item_chip, chipGroup, false) as Chip
                chip.id = View.generateViewId()
                chip.text = nama
                chipGroup.addView(chip)
                val aktif = if (vm.type == null) index == 0 else vm.type == nama
                if (aktif) chipGroup.check(chip.id)
            }
            chipGroup.setOnCheckedStateChangeListener { group, ids ->
                val id = ids.firstOrNull() ?: return@setOnCheckedStateChangeListener
                val nama = group.findViewById<Chip>(id).text.toString()
                val baru = if (nama == tipeFilter.first()) null else nama
                if (baru != vm.type) {
                    vm.type = baru
                    vm.refresh(clear = true)
                }
            }
        }

        swipe.setColorSchemeResources(R.color.bkk_blue, R.color.bkk_orange)
        swipe.setOnRefreshListener { vm.refresh() }
        swipe.setOnChildScrollUpCallback { _, _ -> recycler.canScrollVertically(-1) }
        btnRetry.setOnClickListener { vm.refresh() }

        recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0) return
                val lm = rv.layoutManager as LinearLayoutManager
                if (lm.findLastVisibleItemPosition() >= lm.itemCount - 3) vm.loadMore()
            }
        })
        fun render() {
            val adaDataDiVm = !vm.items.value.isNullOrEmpty()
            val adaDataDiAdapter = adapter.currentList.isNotEmpty()
            val sedangLoadMore = vm.loadingMore.value == true
            val memuatAwal = vm.loading.value == true
            val error = vm.error.value

            if (adaDataDiVm || adaDataDiAdapter || sedangLoadMore) {
                stateView.isVisible = false
                btnRetry.isVisible = false
                return
            }

            stateView.isVisible = !memuatAwal
            if (!memuatAwal) {
                tvState.text = error ?: getString(R.string.data_kosong)
                btnRetry.isVisible = error != null
            } else {
                btnRetry.isVisible = false
            }
        }

        vm.loadInitial()
        vm.items.observe(viewLifecycleOwner) { items ->
            if (items.isNotEmpty()) {
                vm.clearError()
            }
            updateLocationFilter(items)
            applyLocationFilter(items)
            recycler.post { render() }
        }
        vm.loading.observe(viewLifecycleOwner) {
            swipe.isRefreshing = it
            render()
        }
        vm.loadingMore.observe(viewLifecycleOwner) {
            progressMore.isVisible = it
            render()
        }
        vm.error.observe(viewLifecycleOwner) { pesan ->
            if (pesan != null) {
                val sudahAdaData =
                    !vm.items.value.isNullOrEmpty() || adapter.currentList.isNotEmpty()
                if (sudahAdaData) {
                    Toast.makeText(requireContext(), pesan, Toast.LENGTH_SHORT).show()
                    vm.clearError()
                } else {
                    render()
                }
            } else {
                render()
            }
        }
    }
}
    class JobsFragment : ListFragment<Lowongan>() {

        override val vm by viewModels<JobsViewModel>()

        override val searchHint = R.string.cari_lowongan

        override val tipeFilter = listOf(
            "Semua",
            "Penuh Waktu",
            "Kontrak",
            "Magang",
            "Paruh Waktu"
        )

        override val locationFilterEnabled = true

        override fun locationOf(item: Lowongan): String? {
            return item.location
        }

        override fun createAdapter() = LowonganAdapter {
            DetailActivity.open(
                requireContext(),
                DetailActivity.TYPE_JOB,
                it.id
            )
        }
    }
class NewsFragment : ListFragment<Berita>() {
    override val vm by viewModels<NewsViewModel>()
    override val searchHint = R.string.cari_berita
    override fun createAdapter() = BeritaAdapter {
        DetailActivity.open(requireContext(), DetailActivity.TYPE_NEWS, it.id)
    }
}
class CompaniesFragment : ListFragment<Perusahaan>() {
    override val vm by viewModels<CompaniesViewModel>()
    override val searchHint = R.string.cari_perusahaan
    override fun createAdapter() = PerusahaanAdapter {
        DetailActivity.open(requireContext(), DetailActivity.TYPE_COMPANY, it.id)
    }
}
