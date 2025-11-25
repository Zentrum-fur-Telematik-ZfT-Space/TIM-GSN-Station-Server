# TIM GSN Station Server

This is the TIM Ground Station Network (GSN) Station Server Repository, which combines all subelements of a software-defined ground station (like scheduling, SDR setup, satellite propagation) into a single project for CI and Deployment.


## GSN System Overview
The station server is a central part of the TIM GSN, connecting preexisting ground station hardware systems with the GSN, as depicted in the following figure:
![Overview](pictures/overview_diagram.png)

## Station Server Software
This digram shows the main components of the stations server software, also reflected in the folder structure of the repository.
![SW Blocks](pictures/block_diagram.png)


## Installation
A compiled target can be downloaded from the release page.

For manual compilation, JAVA and Maven are required.

```bash
git clone <THIS_REPO_URL>
cd tim-gsn-station-server
mvn install -DskipTests -B
mvn package -DskipTests 
cp application/target/application-code-<version>.jar .
```
This creates a compiled jar file in the package/Target folder and copies it to the root directory.

## Usage
Unpack the orekit-data from [here](https://gitlab.orekit.org/orekit/orekit-data) into the following direcotry: `ext/orekit-data`

Prepare the config file in the same directory, where the compiled jar is located. An example config file:
```json
{
    "system": {
        "registry_address": "<enter_URL_to_registry_here>",
        "timing_offset": 0, 
        "test_mode": false
    },
    "ground_station": {
        "latitude": 49.7870,
        "longitude": 9.9681,
        "altitude": 350,
        "callsign": "",
        "hardware": "Baseband",
        "az": 0.0,
        "el": 90.0
    },
    "fetcher": {
        "rates": {
            "registry": 30,
            "announcer": 10,
            "active_session": 0.1
        }
    },
    "router": {
        "tuning_offset": 0
    },
    "debug": {
        "tx": true,
        "rx": true
    }
}
```

Explanation:
```json
{
    "system": {
        "registry_address": "<enter_URL_to_registry_here>",
        "timing_offset": "adds a time offset to the propagation - useful for testing", 
        "test_mode": "if true, the station is put in static pointing and all available satellites are scheduled for 24h"
    },
    "ground_station": {
        "latitude": "location of ground station",
        "longitude": "location of ground station",
        "altitude": "location of ground station",
        "callsign": "<enter_station_callsign/identifier_here> - no tx if empty -> rx only",
        "hardware": "used hardware -> naming scheme in flowgraph/python script to be started",
        "az": "for test mode: the station is put in static pointing with this azimuth",
        "el": "for test mode: the station is put in static pointing with this elevation"
    },
    "fetcher": {
        "rates": { -> how often the announcers, the registry and the active session is fetched
            "registry": 30,
            "announcer": 10,
            "active_session": 0.1
        }
    },
    "router": {
        "tuning_offset": "frequency tuning offset"
    },
    "debug": { -> activate or deactivate debug prints
        "tx": true,
        "rx": true
    }
}
```
Check for the correct flowgraphs being located in router/gnu.


Run the station server:
```bash
java -jar .\application-code-1.0.jar
```

# Contributing
Contributions are welcome! Please fork the repository, create a feature branch, and submit a pull request.

Also feel free to discuss potential issues or enhancement ideas in the issues section.

# License
This project is licensed under the GNU GPL v3.  
It uses Orekit and Hipparchus, which are licensed under Apache License 2.0.  
See LICENSE and NOTICE files for details.
