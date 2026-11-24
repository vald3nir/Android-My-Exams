package com.vald3nir.myexams.presentation.features.exams.create

import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.vald3nir.myexams.R
import com.vald3nir.myexams.domain.dto.ExamDTO
import com.vald3nir.myexams.domain.enums.CreateExamStep
import com.vald3nir.myexams.repository.usecases.ExamsUseCase
import com.vald3nir.myexams.repository.usecases.LabsUseCase
import com.vald3nir.toolkit.core.baseclasses.BaseUiState
import com.vald3nir.toolkit.core.baseclasses.BaseViewModel
import com.vald3nir.toolkit.core.baseclasses.BaseViewModelParameters
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
internal class CreateExamViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    parameters: BaseViewModelParameters,
    private val examsUseCase: ExamsUseCase,
    labsUseCase: LabsUseCase,
) : BaseViewModel(parameters) {

    private val examFlow = MutableStateFlow(ExamDTO())
    private val stepFlow = MutableStateFlow(CreateExamStep.Pdf)
    val currentStepFlow: StateFlow<CreateExamStep> = stepFlow.asStateFlow()

    val uiModel: StateFlow<CreateExamUiModel> = combine(
        examFlow,
        labsUseCase.loadLabsFlow(),
        labsUseCase.loadTopLabsFlow(),
    ) { exam, labs, topLabs ->
        CreateExamUiModel(
            exam = exam,
            labs = labs,
            topLabs = topLabs
        )
    }.onStart { notifyState(BaseUiState.LoadingState) }
        .onEach { data ->
            notifyState(BaseUiState.ShowState(data))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CreateExamUiModel(),
        )

    fun onExamChanged(exam: ExamDTO) {
        examFlow.value = exam
    }

    fun goToNextStep() {
        stepFlow.value = when (stepFlow.value) {
            CreateExamStep.Pdf    -> CreateExamStep.Date
            CreateExamStep.Date   -> CreateExamStep.Lab
            CreateExamStep.Lab    -> CreateExamStep.Fields
            CreateExamStep.Fields -> CreateExamStep.Fields
        }
    }

    fun goToPreviousStep() {
        when (stepFlow.value) {
            CreateExamStep.Pdf    -> navigateBack()
            CreateExamStep.Date   -> stepFlow.value = CreateExamStep.Pdf
            CreateExamStep.Lab    -> stepFlow.value = CreateExamStep.Date
            CreateExamStep.Fields -> stepFlow.value = CreateExamStep.Lab
        }
    }

    fun onPdfSelected(pdfPath: String) {
        runTaskUiState(
            action = { examsUseCase.parseExamFromPdf(pdfPath) },
            onSuccessEvent = { parsedExam ->
                examFlow.value = mergeParsedExam(examFlow.value, parsedExam)
                stepFlow.value = CreateExamStep.Date
            }
        )
    }

    fun saveExam() {
        runTaskUiState(
            action = {
                examsUseCase.insertExam(exam = examFlow.value)
            },
            onSuccessEvent = {
                notifyState(BaseUiState.FinishState)
            }
        )
    }

    private fun mergeParsedExam(current: ExamDTO, parsed: ExamDTO): ExamDTO {
        return current.copy(
            date = parsed.date ?: current.date,
            lab = parsed.lab ?: current.lab,
            totalCholesterol = parsed.totalCholesterol ?: current.totalCholesterol,
            hdl = parsed.hdl ?: current.hdl,
            notHdl = parsed.notHdl ?: current.notHdl,
            ldl = parsed.ldl ?: current.ldl,
            triglycerides = parsed.triglycerides ?: current.triglycerides,
        )
    }

    fun readPDF(uri: Uri?) {
        if (uri == null) return
        safeLaunch(
            action = { copyPdfToCache(context = context, uri = uri) },
            onSuccessEvent = { pdfPath ->
                onPdfSelected(pdfPath)
            }
        )
    }

    private suspend fun copyPdfToCache(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val cacheFile = File(context.cacheDir, "imported_exam_${System.currentTimeMillis()}.pdf")
        val inputStream = context.contentResolver.openInputStream(uri) ?: error(context.getString(R.string.create_exam_pdf_import_error))
        inputStream.use { input ->
            cacheFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        cacheFile.absolutePath
    }
}