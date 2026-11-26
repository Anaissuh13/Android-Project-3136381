package ie.griffith.digitalatlas.data

//a city the shake feature can send the user to
data class DiscoverCity(val name: String, val latitude: Double, val longitude: Double)

//cities picked from every continent so shaking shows off the whole world, not just europe.
//kept in the app instead of downloaded, so shake to discover still works with a bad connection
//(the place card itself still needs the internet to look the city up)
val DISCOVER_CITIES = listOf(
    DiscoverCity("Dublin", 53.3498, -6.2603),
    DiscoverCity("Galway", 53.2707, -9.0568),
    DiscoverCity("Edinburgh", 55.9533, -3.1883),
    DiscoverCity("London", 51.5074, -0.1278),
    DiscoverCity("Paris", 48.8566, 2.3522),
    DiscoverCity("Amsterdam", 52.3676, 4.9041),
    DiscoverCity("Berlin", 52.5200, 13.4050),
    DiscoverCity("Prague", 50.0755, 14.4378),
    DiscoverCity("Vienna", 48.2082, 16.3738),
    DiscoverCity("Kraków", 50.0647, 19.9450),
    DiscoverCity("Rome", 41.9028, 12.4964),
    DiscoverCity("Venice", 45.4408, 12.3155),
    DiscoverCity("Barcelona", 41.3874, 2.1686),
    DiscoverCity("Lisbon", 38.7223, -9.1393),
    DiscoverCity("Athens", 37.9838, 23.7275),
    DiscoverCity("Istanbul", 41.0082, 28.9784),
    DiscoverCity("Reykjavík", 64.1466, -21.9426),
    DiscoverCity("Marrakesh", 31.6295, -7.9811),
    DiscoverCity("Cairo", 30.0444, 31.2357),
    DiscoverCity("Nairobi", -1.2921, 36.8219),
    DiscoverCity("Cape Town", -33.9249, 18.4241),
    DiscoverCity("Jerusalem", 31.7683, 35.2137),
    DiscoverCity("Dubai", 25.2048, 55.2708),
    DiscoverCity("Mumbai", 19.0760, 72.8777),
    DiscoverCity("Bangkok", 13.7563, 100.5018),
    DiscoverCity("Hanoi", 21.0278, 105.8342),
    DiscoverCity("Singapore", 1.3521, 103.8198),
    DiscoverCity("Hong Kong", 22.3193, 114.1694),
    DiscoverCity("Beijing", 39.9042, 116.4074),
    DiscoverCity("Seoul", 37.5665, 126.9780),
    DiscoverCity("Tokyo", 35.6762, 139.6503),
    DiscoverCity("Kyoto", 35.0116, 135.7681),
    DiscoverCity("Sydney", -33.8688, 151.2093),
    DiscoverCity("Auckland", -36.8485, 174.7633),
    DiscoverCity("Vancouver", 49.2827, -123.1207),
    DiscoverCity("San Francisco", 37.7749, -122.4194),
    DiscoverCity("Toronto", 43.6532, -79.3832),
    DiscoverCity("New York", 40.7128, -74.0060),
    DiscoverCity("Havana", 23.1136, -82.3666),
    DiscoverCity("Mexico City", 19.4326, -99.1332),
    DiscoverCity("Lima", -12.0464, -77.0428),
    DiscoverCity("Rio de Janeiro", -22.9068, -43.1729),
    DiscoverCity("Buenos Aires", -34.6037, -58.3816)
)