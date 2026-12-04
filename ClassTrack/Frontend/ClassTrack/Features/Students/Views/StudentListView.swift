
import SwiftUI

struct StudentListView: View {

    @StateObject private var vm = StudentListViewModel()

    @EnvironmentObject private var router: AppRouter

    @State private var showFilters = false
    @State private var editing: Student? = nil
    @State private var deleting: Student? = nil

    var body: some View {

        List {

            // MARK: - Error Handling

            if let error = vm.error {

                ErrorView(message: error) {

                    Task {
                        await vm.load()
                    }
                }
            }

            // MARK: - Student List

            ForEach(vm.students) { student in

                NavigationLink {

                    StudentDetailView(studentId: student.id)

                } label: {

                    StudentRowView(student: student)
                }
                .swipeActions {

                    Button(role: .destructive) {

                        deleting = student

                    } label: {

                        Label("Delete", systemImage: "trash")
                    }

                    Button {

                        editing = student

                    } label: {

                        Label("Edit", systemImage: "pencil")
                    }
                    .tint(.blue)
                }
            }

            // MARK: - Loading

            if vm.isLoading {
                LoadingView()
            }

            // MARK: - Pagination

            if vm.canLoadMore {

                Button("Load more students") {

                    Task {
                        await vm.load(reset: false)
                    }
                }
                .disabled(vm.isLoading)
            }

            // MARK: - Empty State

            if vm.students.isEmpty &&
                !vm.isLoading &&
                vm.error == nil {

                EmptyStateView(
                    title: "No students found",
                    message: "Add a student or adjust your filters.",
                    symbol: "person.2"
                )
            }
        }
        .navigationTitle("Students")

        // MARK: - Search

        .searchable(
            text: $vm.search,
            prompt: "Name or roll ID"
        )

        .refreshable {
            await vm.load()
        }

        // MARK: - Toolbar

        .toolbar {

            ToolbarItem(placement: .topBarLeading) {

                Button {

                    showFilters = true

                } label: {

                    Label(
                        "Filters",
                        systemImage: "line.3.horizontal.decrease.circle"
                    )
                }
            }

            ToolbarItem(placement: .topBarTrailing) {

                Button {

                    router.showAddStudent = true

                } label: {

                    Label(
                        "Add student",
                        systemImage: "plus"
                    )
                }
            }
        }

        // MARK: - Search Debouncing

        .task(id: vm.search) {

            do {

                try await Task.sleep(
                    for: .milliseconds(350)
                )

                await vm.load()

            } catch {
                // Search task cancelled.
            }
        }

        // MARK: - Filter Changes

        .onChange(of: vm.filter) { _, _ in

            Task {
                await vm.load()
            }
        }

        // MARK: - Refresh Records

        .onReceive(
            NotificationCenter.default.publisher(
                for: .recordsChanged
            )
        ) { _ in

            Task {
                await vm.load()
            }
        }

        // MARK: - Add Student

        .sheet(isPresented: $router.showAddStudent) {

            NavigationStack {
                AddStudentView()
            }
        }

        // MARK: - Edit Student

        .sheet(item: $editing) { student in

            NavigationStack {
                EditStudentView(student: student)
            }
        }

        // MARK: - Filter Students

        .sheet(isPresented: $showFilters) {

            NavigationStack {
                StudentFilterView(filter: $vm.filter)
            }
        }

        // MARK: - Delete Confirmation

        .alert(
            "Remove student from active roster?",
            isPresented: Binding(

                get: {
                    deleting != nil
                },

                set: {
                    if !$0 {
                        deleting = nil
                    }
                }
            )
        ) {

            Button("Cancel", role: .cancel) {

                deleting = nil
            }

            Button("Delete", role: .destructive) {

                if let student = deleting {

                    Task {
                        await vm.delete(student)
                    }
                }

                deleting = nil
            }

        } message: {

            Text("Attendance history and notes will be preserved.")
        }
    }
}
