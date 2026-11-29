cmake_minimum_required(VERSION 3.10)
project(atlasway_settlement CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
add_executable(settlement settlement.cpp)
enable_testing()
add_test(NAME settlement COMMAND settlement)
# Without CMake: g++ -std=c++17 -O2 settlement.cpp -o settlement && ./settlement
