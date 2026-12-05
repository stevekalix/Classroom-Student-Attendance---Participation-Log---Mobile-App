import Foundation
import Combine

@MainActor
class AcademicViewModel: ObservableObject {
    @Published var isLoading = false
    @Published var isSaving = false
    @Published var error: String?
    let service: any AcademicServiceProtocol
    init(service: (any AcademicServiceProtocol)? = nil) { self.service = service ?? AcademicService() }
    func perform(_ operation: () async throws -> Void) async {
        guard !isSaving else { return }
        isSaving = true; error = nil; defer { isSaving = false }
        do { try await operation(); NotificationCenter.default.post(name: .recordsChanged, object: nil) }
        catch is CancellationError {} catch { self.error = error.localizedDescription }
    }
}
@MainActor
final class AcademicListViewModel<Item: Decodable & Identifiable>: AcademicViewModel {
    @Published var items: [Item] = []
    @Published var hasMore = false
    private var page = 0
    private var generation = UUID()
    func load(_ path: String, query: [URLQueryItem] = [], reset: Bool = true) async {
        if !reset && isLoading { return }
        let generation = reset ? UUID() : self.generation
        self.generation = generation
        let next = reset ? 0 : page
        isLoading = true; error = nil
        defer { if self.generation == generation { isLoading = false } }
        do {
            let response: PageResponse<Item> = try await service.get(path, query: query + [URLQueryItem(name: "page", value: String(next)), URLQueryItem(name: "size", value: "30")])
            guard self.generation == generation else { return }
            items = reset ? response.content : items + response.content
            page = next + 1; hasMore = page < response.totalPages
        } catch is CancellationError {} catch { if self.generation == generation { self.error = error.localizedDescription } }
    }
}
@MainActor
final class StudentPerformanceViewModel: AcademicViewModel {
    @Published var summary: StudentPerformance?
    func load(id: Int64, filter: AcademicFilter) async {
        guard filter.isValid else { error = "Start date must be on or before end date."; return }
        isLoading = true; error = nil; defer { isLoading = false }
        do { let result: StudentPerformance = try await service.get("students/\(id)/summary", query: filter.query); try Task.checkCancellation(); summary = result }
        catch is CancellationError {} catch { summary = nil; self.error = error.localizedDescription }
    }
}
@MainActor
final class AnalyticsViewModel: AcademicViewModel {
    @Published var dashboard: AcademicDashboard?
    func load(filter: AcademicFilter) async {
        guard filter.isValid else { error = "Start date must be on or before end date."; return }
        isLoading = true; error = nil; defer { isLoading = false }
        do { let result: AcademicDashboard = try await service.get("analytics/dashboard", query: filter.query); try Task.checkCancellation(); dashboard = result }
        catch is CancellationError {} catch { dashboard = nil; self.error = error.localizedDescription }
    }
}
