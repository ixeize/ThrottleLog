package com.websmithing.gpstracker.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.websmithing.gpstracker.R
import com.websmithing.gpstracker.data.local.PerformanceRecord
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.DecimalFormat

@AndroidEntryPoint
class PerformanceFragment : Fragment() {

    private val viewModel: TrackingViewModel by activityViewModels()

    private lateinit var tvState: TextView
    private lateinit var tvTimer: TextView
    private lateinit var tvLastLap: TextView
    private lateinit var btnReset: MaterialButton
    private lateinit var btnMarkLap: MaterialButton
    private lateinit var toggleTestType: MaterialButtonToggleGroup
    private lateinit var rvRecords: RecyclerView
    private lateinit var adapter: PerformanceAdapter

    private lateinit var tvBest0To60: TextView
    private lateinit var tvBest14Mile: TextView
    private lateinit var tvBestTopSpeed: TextView

    private val timerFormatter = DecimalFormat("0.00s")

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_performance, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindViews(view)
        setupRecyclerView()
        setupListeners()
        observeViewModel()
        
        viewModel.setPerformanceMode(true)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        viewModel.setPerformanceMode(false)
    }

    override fun onResume() {
        super.onResume()
        (requireActivity() as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.title = getString(R.string.nav_performance)
    }

    private fun bindViews(view: View) {
        tvState = view.findViewById(R.id.tvPerfState)
        tvTimer = view.findViewById(R.id.tvPerfTimer)
        tvLastLap = view.findViewById(R.id.tvLastLap)
        btnReset = view.findViewById(R.id.btnResetPerf)
        btnMarkLap = view.findViewById(R.id.btnMarkLap)
        toggleTestType = view.findViewById(R.id.toggleTestType)
        rvRecords = view.findViewById(R.id.rvPerfRecords)
        
        tvBest0To60 = view.findViewById(R.id.tvBest0To60)
        tvBest14Mile = view.findViewById(R.id.tvBest14Mile)
        tvBestTopSpeed = view.findViewById(R.id.tvBestTopSpeed)
    }

    private fun setupRecyclerView() {
        adapter = PerformanceAdapter()
        rvRecords.layoutManager = LinearLayoutManager(requireContext())
        rvRecords.adapter = adapter
    }

    private fun setupListeners() {
        btnReset.setOnClickListener { viewModel.resetPerformanceTimer() }
        btnMarkLap.setOnClickListener { viewModel.setLapStartPoint() }

        toggleTestType.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                val type = when(checkedId) {
                    R.id.btn0to60 -> "0-60"
                    R.id.btn14Mile -> "1/4 MILE"
                    R.id.btnLap -> "LAP"
                    else -> "0-60"
                }
                viewModel.setPerformanceType(type)
                btnMarkLap.visibility = if (type == "LAP") View.VISIBLE else View.GONE
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.performanceState.collect { state ->
                        tvState.text = when(state) {
                            "READY" -> getString(R.string.perf_state_ready)
                            "RUNNING" -> getString(R.string.perf_state_running)
                            "FINISHED" -> getString(R.string.perf_state_finished)
                            else -> getString(R.string.perf_state_idle)
                        }
                        tvState.setTextColor(when(state) {
                            "READY" -> requireContext().getColor(R.color.colorStart)
                            "RUNNING" -> requireContext().getColor(R.color.colorAccent)
                            "FINISHED" -> requireContext().getColor(R.color.telemetryPop)
                            else -> requireContext().getColor(R.color.telemetryPop)
                        })
                    }
                }

                launch {
                    viewModel.performanceTime.collect { time ->
                        tvTimer.text = timerFormatter.format(time)
                    }
                }

                launch {
                    viewModel.performanceResults.collect { results ->
                        adapter.submitList(results)
                    }
                }

                launch {
                    viewModel.performanceType.collect { type ->
                        toggleTestType.check(when(type) {
                            "0-60" -> R.id.btn0to60
                            "1/4 MILE" -> R.id.btn14Mile
                            "LAP" -> R.id.btnLap
                            else -> R.id.btn0to60
                        })
                        btnMarkLap.visibility = if (type == "LAP") View.VISIBLE else View.GONE
                        tvLastLap.visibility = if (type == "LAP") View.VISIBLE else View.GONE
                    }
                }

                launch {
                    viewModel.lastLapTime.collect { time ->
                        tvLastLap.text = getString(R.string.last_lap_format, timerFormatter.format(time))
                    }
                }

                launch {
                    combine(viewModel.performanceResults, viewModel.maxSpeedAllTime, viewModel.unitSystem) { results: List<PerformanceRecord>, maxSpeed: Float, system: String ->
                        val b060 = results.filter { it.type == "0-60 MPH" }.minByOrNull { it.value }
                        val b14m = results.filter { it.type == "1/4 MILE" }.minByOrNull { it.value }
                        Triple(b060, b14m, maxSpeed to system)
                    }.collect { data ->
                        val b060 = data.first
                        val b14m = data.second
                        val speedData = data.third
                        
                        tvBest0To60.text = b060?.let { timerFormatter.format(it.value) } ?: "--s"
                        tvBest14Mile.text = b14m?.let { timerFormatter.format(it.value) } ?: "--s"
                        
                        val maxSpeed = speedData.first
                        val system = speedData.second
                        val converted = if (system == "metric") maxSpeed * 3.6f else maxSpeed * 2.23694f
                        tvBestTopSpeed.text = "${converted.toInt()} ${if (system == "metric") "KM/H" else "MPH"}"
                    }
                }
            }
        }
    }

    class PerformanceAdapter : RecyclerView.Adapter<PerformanceAdapter.ViewHolder>() {
        private var records = listOf<PerformanceRecord>()

        fun submitList(newList: List<PerformanceRecord>) {
            records = newList
            notifyDataSetChanged()
        }

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val title: TextView = view.findViewById(android.R.id.text1)
            val desc: TextView = view.findViewById(android.R.id.text2)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(android.R.layout.simple_list_item_2, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = records[position]
            holder.title.text = item.type
            holder.desc.text = String.format(java.util.Locale.getDefault(), "%.2fs", item.value)
            holder.title.setTextColor(holder.itemView.context.getColor(R.color.telemetryPop))
            holder.desc.setTextColor(android.graphics.Color.WHITE)
        }

        override fun getItemCount() = records.size
    }
}
