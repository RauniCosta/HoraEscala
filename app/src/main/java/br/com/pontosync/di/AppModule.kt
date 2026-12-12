package br.com.pontosync.di

import androidx.room.Room
import br.com.pontosync.data.local.PontoSyncDatabase
import br.com.pontosync.data.local.SharedPreferencesJustificationHistoryRepository
import br.com.pontosync.data.local.SharedPreferencesPunchReminderConfigRepository
import br.com.pontosync.data.local.SharedPreferencesUserProfileRepository
import br.com.pontosync.data.pdf.AndroidPdfBoxJustificationPdfService
import br.com.pontosync.data.pdf.AndroidPdfBoxOfficialLetterPdfService
import br.com.pontosync.data.pdf.AndroidPdfBoxTextExtractor
import br.com.pontosync.data.pdf.JustificationPdfService
import br.com.pontosync.data.pdf.OfficialLetterPdfService
import br.com.pontosync.data.pdf.PdfTextExtractor
import br.com.pontosync.data.reminder.AndroidPunchReminderScheduler
import br.com.pontosync.data.remote.HolidayApiService
import br.com.pontosync.data.repository.CompensationRepositoryImpl
import br.com.pontosync.data.repository.HolidayRepositoryImpl
import br.com.pontosync.data.repository.PreJustificationRepositoryImpl
import br.com.pontosync.data.repository.PunchReceiptRepositoryImpl
import br.com.pontosync.data.repository.TimeCardRepositoryImpl
import br.com.pontosync.domain.parser.EspelhoPontoTextParser
import br.com.pontosync.domain.parser.JustificationReportTextParser
import br.com.pontosync.domain.parser.PunchReceiptParser
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import br.com.pontosync.domain.repository.JustificationHistoryRepository
import br.com.pontosync.domain.repository.PreJustificationRepository
import br.com.pontosync.domain.repository.PunchReceiptRepository
import br.com.pontosync.domain.repository.PunchReminderConfigRepository
import br.com.pontosync.domain.repository.PunchReminderController
import br.com.pontosync.domain.repository.TimeCardRepository
import br.com.pontosync.domain.repository.UserProfileRepository
import br.com.pontosync.domain.usecase.BuildPreJustificationsAndForecastUseCase
import br.com.pontosync.domain.usecase.CalculateHourBalanceUseCase
import br.com.pontosync.domain.usecase.ComputeNextPunchReminderUseCase
import br.com.pontosync.domain.usecase.GenerateCoordinatorReportUseCase
import br.com.pontosync.domain.usecase.GenerateJustificationEmailUseCase
import br.com.pontosync.domain.usecase.GenerateOfficialLetterUseCase
import br.com.pontosync.domain.usecase.ScheduleCompensationUseCase
import br.com.pontosync.ui.central.CentralHubViewModel
import br.com.pontosync.ui.dashboard.DashboardViewModel
import br.com.pontosync.ui.importer.ImportViewModel
import br.com.pontosync.ui.justification.JustificationViewModel
import br.com.pontosync.ui.letters.LettersViewModel
import br.com.pontosync.ui.punch.PunchTrackerViewModel
import br.com.pontosync.ui.schedule.ScheduleCompensationViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

val appModule = module {
    single {
        Room.databaseBuilder(
            androidContext(),
            PontoSyncDatabase::class.java,
            "pontosync.db"
        )
            .addMigrations(PontoSyncDatabase.MIGRATION_1_2, PontoSyncDatabase.MIGRATION_2_3)
            .fallbackToDestructiveMigration(false)
            .build()
    }

    single { get<PontoSyncDatabase>().timeCardDao() }
    single { get<PontoSyncDatabase>().holidayDao() }
    single { get<PontoSyncDatabase>().compensationDao() }
    single { get<PontoSyncDatabase>().punchReceiptDao() }
    single { get<PontoSyncDatabase>().preJustificationDao() }

    single<HolidayApiService> {
        Retrofit.Builder()
            .baseUrl(HolidayApiService.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(HolidayApiService::class.java)
    }

    single<PdfTextExtractor> { AndroidPdfBoxTextExtractor(androidContext()) }
    single<JustificationPdfService> { AndroidPdfBoxJustificationPdfService(androidContext()) }
    single<OfficialLetterPdfService> { AndroidPdfBoxOfficialLetterPdfService(androidContext()) }
    single { EspelhoPontoTextParser() }
    single { JustificationReportTextParser() }
    single { PunchReceiptParser() }

    single<TimeCardRepository> { TimeCardRepositoryImpl(get(), get(), get()) }
    single<HolidayRepository> { HolidayRepositoryImpl(get(), get()) }
    single<CompensationRepository> { CompensationRepositoryImpl(get()) }
    single<UserProfileRepository> { SharedPreferencesUserProfileRepository(androidContext()) }
    single<JustificationHistoryRepository> { SharedPreferencesJustificationHistoryRepository(androidContext()) }
    single<PreJustificationRepository> { PreJustificationRepositoryImpl(get()) }
    single<PunchReceiptRepository> { PunchReceiptRepositoryImpl(androidContext(), get(), get()) }
    single<PunchReminderConfigRepository> { SharedPreferencesPunchReminderConfigRepository(androidContext()) }
    single<PunchReminderController> {
        AndroidPunchReminderScheduler(
            appContext = androidContext(),
            configRepository = get(),
            receiptRepository = get(),
            holidayRepository = get(),
            compensationRepository = get(),
            computeUseCase = get()
        )
    }

    factory { CalculateHourBalanceUseCase() }
    factory { ComputeNextPunchReminderUseCase() }
    factory { BuildPreJustificationsAndForecastUseCase(get()) }
    factory { ScheduleCompensationUseCase(get(), get()) }
    factory { GenerateCoordinatorReportUseCase() }
    factory { GenerateJustificationEmailUseCase() }
    factory { GenerateOfficialLetterUseCase() }

    viewModel { DashboardViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { PunchTrackerViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { ImportViewModel(get(), get()) }
    viewModel { ScheduleCompensationViewModel(get(), get(), get(), get(), get(), get(), get()) }
    viewModel { JustificationViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { LettersViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { CentralHubViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
}
