package com.pocketworld.app.ui.add

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.google.android.material.transition.MaterialSharedAxis
import com.pocketworld.app.R
import com.pocketworld.app.data.model.Category
import com.pocketworld.app.databinding.FragmentAddPlaceBinding
import com.pocketworld.app.databinding.ItemAddPhotoBinding
import com.pocketworld.app.databinding.ItemAddPhotoTileBinding
import com.pocketworld.app.databinding.SheetPhotoSourceBinding
import com.pocketworld.app.ui.common.revealWhenLoaded
import com.pocketworld.app.ui.common.AppViewModelFactory
import com.pocketworld.app.ui.common.applySystemBarPadding
import com.pocketworld.app.ui.common.dp
import com.pocketworld.app.ui.common.keepFocusedChildVisible
import com.pocketworld.app.ui.common.revealFocusedChild
import com.pocketworld.app.ui.common.collectWhileStarted
import com.pocketworld.app.ui.common.loadPlaceImage
import com.pocketworld.app.ui.common.navigateBackFrom
import com.pocketworld.app.ui.common.pop
import com.pocketworld.app.ui.common.shake
import com.pocketworld.app.util.Formatters
import java.io.File
import java.util.Calendar
import java.util.TimeZone

/** Screen for adding a place or event. Also used for editing when placeId is given. */
class AddPlaceFragment : Fragment(R.layout.fragment_add_place) {

    private var _binding: FragmentAddPlaceBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AddPlaceViewModel by viewModels { AppViewModelFactory.Factory }
    private var map: GoogleMap? = null
    private lateinit var photoAdapter: PhotoEditAdapter

    private val pickPhotos = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        viewModel.addPhotos(uris)
    }

    private val takePhoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = viewModel.pendingCameraUri
        if (success && uri != null) viewModel.addPhotos(listOf(Uri.parse(uri)))
        viewModel.pendingCameraUri = null
    }

    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) useMyLocation()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterTransition = MaterialSharedAxis(MaterialSharedAxis.Z, true)
        returnTransition = MaterialSharedAxis(MaterialSharedAxis.Z, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAddPlaceBinding.bind(view)
        binding.appBar.applySystemBarPadding(top = true)
        binding.saveBar.applySystemBarPadding(bottom = true)
        setupScrollPadding()

        binding.toolbar.setTitle(if (viewModel.isEditing) R.string.edit_title else R.string.add_title)
        binding.toolbar.setNavigationOnClickListener { attemptExit() }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = attemptExit()
        })

        setupMap()
        setupPhotos()
        setupCategoryChips()
        setupHoursAndEvent()
        setupTextFields()

        binding.btnSave.setOnClickListener { save() }

        collectWhileStarted(viewModel.events) { event ->
            when (event) {
                is AddPlaceViewModel.Event.Prefilled -> {
                    binding.etName.setText(event.data.name)
                    binding.etDescription.setText(event.data.description)
                    binding.etPhone.setText(event.data.phone)
                    binding.etWebsite.setText(event.data.website)
                    viewModel.dirty = false
                    viewModel.location.value?.let { map?.moveCamera(CameraUpdateFactory.newLatLngZoom(it, 16f)) }
                }
                is AddPlaceViewModel.Event.Saved -> {
                    Toast.makeText(requireContext(), if (event.wasNew) R.string.add_saved else R.string.add_updated, Toast.LENGTH_SHORT).show()
                    // The map screen selects the new place with this id
                    findNavController().previousBackStackEntry?.savedStateHandle?.set(KEY_NEW_PLACE, event.placeId)
                    navigateBackFrom(R.id.addPlaceFragment)
                }
            }
        }
        collectWhileStarted(viewModel.saving) { saving ->
            binding.progress.isVisible = saving
            binding.btnSave.isEnabled = !saving
            binding.btnSave.text = if (saving) "" else getString(R.string.add_save)
            binding.btnSave.icon = if (saving) null else ContextCompat.getDrawable(requireContext(), R.drawable.ic_check)
        }
    }

    private fun setupMap() {
        val mapFragment = childFragmentManager.findFragmentById(R.id.picker_map) as SupportMapFragment
        mapFragment.getMapAsync { googleMap ->
            if (_binding == null) return@getMapAsync
            map = googleMap
            googleMap.revealWhenLoaded(binding.mapCover)
            val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            googleMap.setMapStyle(MapStyleOptions.loadRawResourceStyle(requireContext(), if (night) R.raw.map_style_dark else R.raw.map_style_light))
            googleMap.uiSettings.isMapToolbarEnabled = false
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(viewModel.initialLocation(), 16f))

            var userMoved = false
            googleMap.setOnCameraMoveStartedListener { reason ->
                userMoved = reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE
                val b = _binding ?: return@setOnCameraMoveStartedListener
                b.ivCenterPin.animate().translationY(-18f * b.root.resources.displayMetrics.density).setDuration(150).start()
            }
            googleMap.setOnCameraIdleListener {
                val b = _binding ?: return@setOnCameraIdleListener
                b.ivCenterPin.animate().translationY(0f)
                    .setInterpolator(android.view.animation.BounceInterpolator()).setDuration(450).start()
                // The map also reports idle when it opens or the phone rotates.
                // Those should not overwrite the address, only a move by the user should.
                if (userMoved) {
                    userMoved = false
                    viewModel.setLocation(googleMap.cameraPosition.target, fromUser = true)
                } else if (!viewModel.isEditing && viewModel.location.value == null) {
                    viewModel.setLocation(googleMap.cameraPosition.target, fromUser = false)
                }
            }
        }
        binding.btnMyLocation.setOnClickListener {
            if (viewModel.hasLocationPermission()) useMyLocation()
            else locationPermission.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION))
        }

        collectWhileStarted(viewModel.address) { text ->
            if (binding.etAddress.text?.toString() != text) binding.etAddress.setText(text)
        }
        collectWhileStarted(viewModel.geocoding) { busy ->
            binding.tilAddress.helperText = if (busy) getString(R.string.add_finding_address) else null
        }
    }

    private fun useMyLocation() {
        binding.btnMyLocation.isEnabled = false
        viewModel.useMyLocation { latLng ->
            _binding?.btnMyLocation?.isEnabled = true
            if (latLng != null) map?.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 17f), 800, null)
            else _binding?.let { Snackbar.make(it.coordinator, R.string.location_unavailable, Snackbar.LENGTH_LONG).setAnchorView(it.saveBar).show() }
        }
    }

    private fun setupPhotos() {
        photoAdapter = PhotoEditAdapter(
            onAdd = { showPhotoSourceSheet() },
            onRemove = { item ->
                when (item) {
                    is PhotoItem.New -> viewModel.removeNewPhoto(item.uri)
                    is PhotoItem.Existing -> viewModel.removeExistingPhoto(item.photo)
                }
            }
        )
        binding.rvPhotos.layoutManager = LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
        binding.rvPhotos.adapter = photoAdapter
        collectWhileStarted(viewModel.newPhotos) { refreshPhotos() }
        collectWhileStarted(viewModel.existingPhotos) { refreshPhotos() }
    }

    private fun refreshPhotos() {
        val category = Category.from(viewModel.category.value)
        val items = viewModel.existingPhotos.value.map { PhotoItem.Existing(it) } +
            viewModel.newPhotos.value.map { PhotoItem.New(it) }
        photoAdapter.submit(items, category)
    }

    private fun showPhotoSourceSheet() {
        val dialog = BottomSheetDialog(requireContext())
        val sheet = SheetPhotoSourceBinding.inflate(layoutInflater)
        sheet.btnCamera.setOnClickListener {
            dialog.dismiss()
            launchCamera()
        }
        sheet.btnGallery.setOnClickListener {
            dialog.dismiss()
            pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        dialog.setContentView(sheet.root)
        dialog.show()
    }

    /** The camera app writes the photo to this file */
    private fun launchCamera() {
        val dir = File(requireContext().cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.fileprovider", file)
        viewModel.pendingCameraUri = uri.toString()
        try {
            takePhoto.launch(uri)
        } catch (e: Exception) { // no camera app
            viewModel.pendingCameraUri = null
            Toast.makeText(requireContext(), R.string.camera_not_found, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupCategoryChips() {
        val group = binding.chipCategory
        group.removeAllViews()
        Category.entries.forEach { cat ->
            val chip = (layoutInflater.inflate(R.layout.item_filter_chip, group, false) as Chip).apply {
                id = View.generateViewId()
                isSaveEnabled = false
                setText(cat.titleRes)
                setChipIconResource(cat.iconRes)
                chipIconTint = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(ContextCompat.getColor(context, R.color.k_on_ink), ContextCompat.getColor(context, cat.colorRes))
                )
                elevation = 0f
                tag = cat
            }
            group.addView(chip)
        }
        group.setOnCheckedStateChangeListener { g, ids ->
            val chip = ids.firstOrNull()?.let { g.findViewById<Chip>(it) }
            chip?.pop()
            binding.tvCategoryError.isVisible = false
            viewModel.setCategory(chip?.tag as? Category)
        }
        collectWhileStarted(viewModel.category) { name ->
            for (i in 0 until group.childCount) {
                val c = group.getChildAt(i) as Chip
                val shouldCheck = (c.tag as Category).name == name
                if (c.isChecked != shouldCheck) c.isChecked = shouldCheck
            }
            refreshPhotos()
        }
    }

    private fun setupHoursAndEvent() {
        binding.btnOpenTime.setOnClickListener {
            pickTime(TAG_OPEN_TIME, viewModel.openMinute.value, getString(R.string.add_open_time))
        }
        binding.btnCloseTime.setOnClickListener {
            pickTime(TAG_CLOSE_TIME, viewModel.closeMinute.value % (24 * 60), getString(R.string.add_close_time))
        }
        collectWhileStarted(viewModel.openMinute) {
            binding.btnOpenTime.text = "${getString(R.string.add_open_time)} · ${Formatters.minuteToClock(it)}"
        }
        collectWhileStarted(viewModel.closeMinute) {
            binding.btnCloseTime.text = "${getString(R.string.add_close_time)} · ${Formatters.minuteToClock(it)}"
        }
        binding.switchAllDay.setOnCheckedChangeListener { _, checked -> viewModel.setAllDay(checked) }
        collectWhileStarted(viewModel.allDay) { allDay ->
            if (binding.switchAllDay.isChecked != allDay) binding.switchAllDay.isChecked = allDay
            TransitionManager.beginDelayedTransition(binding.form, AutoTransition().setDuration(200))
            binding.hoursRow.isVisible = !allDay
        }

        binding.switchEvent.setOnCheckedChangeListener { _, checked -> viewModel.setIsEvent(checked) }
        collectWhileStarted(viewModel.isEvent) { isEvent ->
            if (binding.switchEvent.isChecked != isEvent) binding.switchEvent.isChecked = isEvent
            TransitionManager.beginDelayedTransition(binding.eventContainer, AutoTransition().setDuration(220))
            binding.btnEventDate.isVisible = isEvent
        }
        collectWhileStarted(viewModel.eventStart) { time ->
            binding.btnEventDate.text = time?.let { Formatters.eventDate(requireContext(), it) } ?: getString(R.string.add_event_pick)
        }
        binding.btnEventDate.setOnClickListener { pickEventDate() }
        reattachPickerListeners()
    }

    /** Selected day (UTC) while the time picker is open */
    private var pendingEventDayUtc: Long = -1L

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(STATE_EVENT_DAY, pendingEventDayUtc)
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        if (savedInstanceState != null) pendingEventDayUtc = savedInstanceState.getLong(STATE_EVENT_DAY, -1L)
    }

    private fun pickTime(tag: String, currentMinute: Int, title: String) {
        if (childFragmentManager.findFragmentByTag(tag) != null) return
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(currentMinute / 60)
            .setMinute(currentMinute % 60)
            .setTitleText(title)
            .build()
        attachTimeListener(tag, picker)
        picker.show(childFragmentManager, tag)
    }

    private fun attachTimeListener(tag: String, picker: MaterialTimePicker) {
        picker.addOnPositiveButtonClickListener {
            val minute = picker.hour * 60 + picker.minute
            when (tag) {
                TAG_OPEN_TIME -> viewModel.setHours(open = minute)
                TAG_CLOSE_TIME -> viewModel.setHours(close = minute)
                TAG_EVENT_TIME -> setEventTime(minute)
            }
        }
    }

    /** First the date, then the time */
    private fun pickEventDate() {
        if (childFragmentManager.findFragmentByTag(TAG_EVENT_DATE) != null) return
        val constraints = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointForward.now())
            .build()
        val datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.add_event_date)
            .setCalendarConstraints(constraints)
            .setSelection(viewModel.eventStart.value?.let(::toUtcMidnight) ?: MaterialDatePicker.todayInUtcMilliseconds())
            .build()
        attachDateListener(datePicker)
        datePicker.show(childFragmentManager, TAG_EVENT_DATE)
    }

    private fun attachDateListener(picker: MaterialDatePicker<Long>) {
        picker.addOnPositiveButtonClickListener { utcMillis ->
            pendingEventDayUtc = utcMillis
            val current = viewModel.eventStart.value?.let { time ->
                Calendar.getInstance().run { timeInMillis = time; get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE) }
            }
            pickTime(TAG_EVENT_TIME, current ?: (20 * 60), getString(R.string.add_event_date))
        }
    }

    /** The date picker works with UTC midnight */
    private fun toUtcMidnight(time: Long): Long {
        val local = Calendar.getInstance().apply { timeInMillis = time }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    private fun setEventTime(minute: Int) {
        if (pendingEventDayUtc < 0) return
        // UTC midnight to local date
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = pendingEventDayUtc }
        val local = Calendar.getInstance().apply {
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), minute / 60, minute % 60, 0)
            set(Calendar.MILLISECOND, 0)
        }
        viewModel.setEventStart(local.timeInMillis)
        pendingEventDayUtc = -1L
    }

    /** The pickers survive rotation but their listeners don't, so attach them again. */
    @Suppress("UNCHECKED_CAST")
    private fun reattachPickerListeners() {
        listOf(TAG_OPEN_TIME, TAG_CLOSE_TIME, TAG_EVENT_TIME).forEach { tag ->
            (childFragmentManager.findFragmentByTag(tag) as? MaterialTimePicker)?.let { attachTimeListener(tag, it) }
        }
        (childFragmentManager.findFragmentByTag(TAG_EVENT_DATE) as? MaterialDatePicker<Long>)?.let { attachDateListener(it) }
    }

    private fun setupTextFields() {
        binding.etName.doAfterTextChanged { binding.tilName.error = null; markDirty() }
        binding.etDescription.doAfterTextChanged { binding.tilDescription.error = null; markDirty() }
        binding.etPhone.doAfterTextChanged { markDirty() }
        binding.etWebsite.doAfterTextChanged { markDirty() }
        binding.etAddress.doAfterTextChanged {
            if (binding.etAddress.hasFocus()) viewModel.dirty = true
            viewModel.setAddress(it?.toString().orEmpty())
        }
    }

    private fun markDirty() {
        if (binding.etName.hasFocus() || binding.etDescription.hasFocus() || binding.etPhone.hasFocus() || binding.etWebsite.hasFocus()) {
            viewModel.dirty = true
        }
    }

    private fun save() {
        val errors = viewModel.save(
            name = binding.etName.text?.toString().orEmpty(),
            description = binding.etDescription.text?.toString().orEmpty(),
            phone = binding.etPhone.text?.toString().orEmpty(),
            website = binding.etWebsite.text?.toString().orEmpty()
        )
        if (errors.isEmpty()) return
        var firstErrorView: View? = null
        errors.forEach { e ->
            val v: View = when (e) {
                AddPlaceViewModel.Error.NAME -> binding.tilName.also { it.error = getString(R.string.add_err_name) }
                AddPlaceViewModel.Error.CATEGORY -> binding.chipCategory.also { binding.tvCategoryError.isVisible = true }
                AddPlaceViewModel.Error.DESCRIPTION -> binding.tilDescription.also { it.error = getString(R.string.add_err_description) }
                AddPlaceViewModel.Error.EVENT_DATE -> binding.btnEventDate.also {
                    Snackbar.make(binding.coordinator, R.string.add_err_event_date, Snackbar.LENGTH_SHORT).setAnchorView(binding.saveBar).show()
                }
            }
            if (firstErrorView == null) firstErrorView = v
            v.shake()
        }
        firstErrorView?.let { v -> binding.scroll.post { _binding?.scroll?.smoothScrollTo(0, (v.top - 80).coerceAtLeast(0)) } }
    }

    private fun attemptExit() {
        if (!viewModel.dirty) {
            navigateBackFrom(R.id.addPlaceFragment)
            return
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.add_discard_title)
            .setMessage(R.string.add_discard_msg)
            .setPositiveButton(R.string.add_discard) { _, _ -> navigateBackFrom(R.id.addPlaceFragment) }
            .setNegativeButton(R.string.add_keep_editing, null)
            .show()
    }

    private var keyboardHeight = 0

    /** Bottom padding is the height of the Save bar or the keyboard, whichever is bigger. */
    private fun setupScrollPadding() {
        binding.saveBar.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) updateScrollPadding()
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.scroll) { v, insets ->
            val newHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            val opened = newHeight > 0 && keyboardHeight == 0
            keyboardHeight = newHeight
            updateScrollPadding()
            if (opened) v.post { (v as NestedScrollView).revealFocusedChild() }
            insets
        }
        binding.scroll.keepFocusedChildVisible()
    }

    private fun updateScrollPadding() {
        val b = _binding ?: return
        val bottom = maxOf(b.saveBar.height, keyboardHeight) + 16.dp
        if (b.scroll.paddingBottom != bottom) b.scroll.updatePadding(bottom = bottom)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Map callbacks can still come after the view is destroyed
        map?.let { m ->
            runCatching {
                m.setOnCameraMoveStartedListener(null)
                m.setOnCameraIdleListener(null)
            }
        }
        _binding?.ivCenterPin?.animate()?.cancel()
        map = null
        _binding = null
    }

    companion object {
        const val KEY_NEW_PLACE = "new_place_id"
        private const val TAG_OPEN_TIME = "time_open"
        private const val TAG_CLOSE_TIME = "time_close"
        private const val TAG_EVENT_TIME = "time_event"
        private const val TAG_EVENT_DATE = "date_event"
        private const val STATE_EVENT_DAY = "pending_event_day"
    }
}

sealed class PhotoItem {
    data class Existing(val photo: com.pocketworld.app.data.model.PhotoEntity) : PhotoItem()
    data class New(val uri: String) : PhotoItem()
}

/** Photo list, the first item is the "Add photo" button */
class PhotoEditAdapter(
    private val onAdd: () -> Unit,
    private val onRemove: (PhotoItem) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var items: List<PhotoItem> = emptyList()
    private var category: Category = Category.CAFE

    @Suppress("NotifyDataSetChanged")
    fun submit(list: List<PhotoItem>, category: Category) {
        items = list
        this.category = category
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size + 1
    override fun getItemViewType(position: Int) = if (position == 0) TYPE_ADD else TYPE_PHOTO

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_ADD) AddHolder(ItemAddPhotoTileBinding.inflate(inflater, parent, false))
        else PhotoHolder(ItemAddPhotoBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is AddHolder -> holder.b.tile.setOnClickListener { onAdd() }
            is PhotoHolder -> {
                val item = items[position - 1]
                val uri = when (item) {
                    is PhotoItem.Existing -> item.photo.uri
                    is PhotoItem.New -> item.uri
                }
                holder.b.ivPhoto.loadPlaceImage(uri, category, position.toLong())
                holder.b.btnRemove.setOnClickListener { onRemove(item) }
            }
        }
    }

    class AddHolder(val b: ItemAddPhotoTileBinding) : RecyclerView.ViewHolder(b.root)
    class PhotoHolder(val b: ItemAddPhotoBinding) : RecyclerView.ViewHolder(b.root)

    companion object {
        private const val TYPE_ADD = 0
        private const val TYPE_PHOTO = 1
    }
}
