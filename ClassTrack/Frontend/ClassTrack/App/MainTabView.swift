import SwiftUI
struct MainTabView: View {
 @EnvironmentObject private var router: AppRouter
 var body: some View {
 TabView(selection: $router.tab) {
 NavigationStack { AnalyticsView(isDashboard: true) }.tabItem { Label("Dashboard", systemImage: "square.grid.2x2.fill") }.tag(0)
 NavigationStack { ClassroomListView() }.tabItem { Label("Classrooms", systemImage: "building.2.fill") }.tag(4)
 NavigationStack { StudentListView() }.tabItem { Label("Students", systemImage: "person.2.fill") }.tag(1)
 NavigationStack { SessionAttendanceView() }.tabItem { Label("Attendance", systemImage: "checklist") }.tag(2)
 NavigationStack { MoreView() }.tabItem { Label("More", systemImage: "ellipsis.circle") }.tag(3)
 }
 }
}
