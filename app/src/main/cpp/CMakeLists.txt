cmake_minimum_required(VERSION 3.22.1)
project("netmeter_app_indexer")

add_library(netmeter_app_indexer SHARED app_indexer.cpp)
target_compile_features(netmeter_app_indexer PRIVATE cxx_std_17)
target_link_libraries(netmeter_app_indexer log)
