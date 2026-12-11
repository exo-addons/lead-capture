<template>
<v-app class="VuetifyApp" color="transaprent" id="resourcesManagementApp">
    <main>
        <div :class="alert_type" class="alert" id v-if="alert">
            <i :class="alertIcon"></i>
            {{message}}
        </div>
        <v-flex>
            <v-data-table :headers="headers" :items="resources" sort-by="id" sort-desc class="elevation-1">
                <template v-slot:top>
                    <v-toolbar flat color="white">
                        <v-toolbar-title>{{$t('exoplatform.LeadCapture.resourcesManagement.resourcesList','Resources list')}}</v-toolbar-title>
                        <v-divider class="mx-4" inset vertical></v-divider>
                        <v-spacer></v-spacer>
                        <v-dialog v-model="dialog" max-width="500px">
                            <template v-slot:activator="{ on }">
                                <v-btn color="primary" dark class="mb-2" v-on="on">{{$t('exoplatform.LeadCapture.resourcesManagement.newResource','New Resource')}}</v-btn>
                            </template>
                            <v-card>
                                <v-card-title>
                                    <span class="headline">{{ formTitle }}</span>
                                </v-card-title>

                                <v-card-text>
                                    <v-container>
                                        <v-row>
                                            <v-col cols="12" sm="6" md="12">
                                                <v-text-field v-model="editedItem.name" :label="$t('exoplatform.LeadCapture.resourcesManagement.resourceName','Resource name')"></v-text-field>
                                            </v-col>
                                            <v-col cols="12" sm="6" md="12">
                                                <v-select v-model="editedItem.type" :items="typeList" item-text="title" item-value="value" :rules="[rules.required]" :label="$t('exoplatform.LeadCapture.resourcesManagement.type','Type')" required></v-select>

                                            </v-col>
                                            <v-col cols="12" sm="6" md="12">
                                                <v-text-field v-model="editedItem.path" :label="$t('exoplatform.LeadCapture.resourcesManagement.path','Path')"></v-text-field>
                                            </v-col>
                                            <v-col cols="12" sm="6" md="12">
                                                <v-text-field v-model="editedItem.url" :label="$t('exoplatform.LeadCapture.resourcesManagement.downloadUrl','Download Url')"></v-text-field>
                                            </v-col>
                                        </v-row>
                                    </v-container>
                                </v-card-text>

                                <v-card-actions>
                                    <v-spacer></v-spacer>
                                    <v-btn color="blue darken-1" text @click="close">{{$t('exoplatform.LeadCapture.leadManagement.cancel','Cancel')}}</v-btn>
                                    <v-btn color="blue darken-1" text @click="save">{{$t('exoplatform.LeadCapture.leadManagement.save','Save')}}</v-btn>
                                </v-card-actions>
                            </v-card>
                        </v-dialog>
                    </v-toolbar>
                </template>
                <template v-slot:item.type="{ item }"> {{ getTypeTitle(item)}}</template>
                <template v-slot:item.action="{ item }">
                     <v-icon small class="mr-2" @click="editItem(item)">
                        edit
                    </v-icon>
                    <v-icon small @click="deleteItem(item)">
                        delete
                    </v-icon>
                </template>
                <template v-slot:no-data>{{$t('exoplatform.LeadCapture.resourcesManagement.noResources','No Resources')}}</template>
            </v-data-table>
        </v-flex>
    </main>
</v-app>
</template>

<script>
export default {
    data: () => ({
        alert: false,
        message: '',
        alert_type: '',
        alertIcon: '',
        valid: true,
        resources: [],
        rules: {
            required: value => !!value || 'Required.',
            counter: value => value.length >= 3 || 'Min 3 characters',
        },
        typeList: [{
                title: 'Case study',
                value: 'caseStudy'
            },
            {
                title: 'White paper',
                value: 'whitePaper'
            }
        ],
        dialog: false,

        editedIndex: -1,
        editedItem: {
            name: '',
            type: '',
            path: '',
            url: '',
        },
        defaultItem: {
            name: '',
            type: '',
            path: '',
            url: '',
        },
    }),

    computed: {
        formTitle() {
            return this.editedIndex === -1 ? 'New Resource' : 'Edit Resource'
        },
                headers() {
            return [{
                text: this.$t(`exoplatform.LeadCapture.resourcesManagement.resourceName`,''),
                align: 'center',
                sortable: true,
                value: 'name',
            },
            {
                text: this.$t(`exoplatform.LeadCapture.resourcesManagement.type`,''),
                align: 'center',
                sortable: true,
                value: 'type',
            },
            {
                text: this.$t(`exoplatform.LeadCapture.resourcesManagement.path`,''),
                align: 'center',
                sortable: true,
                value: 'path',
            },
            {
                text: this.$t(`exoplatform.LeadCapture.resourcesManagement.downloadUrl`,''),
                align: 'center',
                sortable: true,
                value: 'url',
            },
            {
                text: 'Actions',
                align: 'center',
                sortable: true,
                value: 'action',
            },
            ]

        }
    },

    watch: {
        dialog(val) {
            return val || this.close();
        },
    },

    created() {
        this.initialize()
    },
    methods: {

        initialize() {
            fetch(`/portal/rest/leadcapture/lcresources/resources`, {
                    credentials: 'include',
                })
                .then((resp) => resp.json())
                .then((resp) => {
                    this.resources = resp;
                });
        },

        cancel() {
            this.initialize()
        },

        editItem(item) {
            this.editedIndex = this.resources.indexOf(item)
            this.editedItem = Object.assign({}, item)
            this.dialog = true
        },

        deleteItem(item) {
            const index = this.resources.indexOf(item)
            //confirm('Are you sure you want to delete this item?') &&
            this.resources.splice(index, 1)
            this.delete_(item)
        },

        close() {
            this.dialog = false
            setTimeout(() => {
                this.editedItem = Object.assign({}, this.defaultItem)
                this.editedIndex = -1
            }, 300)
        },

        save() {
            if (this.editedIndex > -1) {
                Object.assign(this.resources[this.editedIndex], this.editedItem)
                this.update()
            } else {
                this.resources.push(this.editedItem)
                this.add()
            }
            this.close()
        },
        add() {
            fetch(`/portal/rest/leadcapture/lcresources/resources`, {
                    method: 'post',
                    credentials: 'include',
                    headers: {
                        'Content-Type': 'application/json',
                    },
                    body: JSON.stringify(this.editedItem),
                })
                .then((result) => {
                    if (!result.ok) {
                        throw result;
                    }
                })
                .then((response) => {
                    this.initialize();
                    this.displaySusccessMessage('Resource added');
                })
                .catch((result) => {
                    this.initialize();
                    this.displayRequestError(result);
                });
        },

        update() {
            fetch(`/portal/rest/leadcapture/lcresources/resources`, {
                    method: 'put',
                    credentials: 'include',
                    headers: {
                        'Content-Type': 'application/json',
                    },
                    body: JSON.stringify(this.editedItem),
                })
                .then((result) => {
                    if (!result.ok) {
                        throw result;
                    }
                })
                .then((response) => {
                    this.initialize();
                    this.displaySusccessMessage('Resource updated');
                })
                .catch((result) => {
                    this.initialize();
                    this.displayRequestError(result);
                });
        },

        delete_(item) {
            fetch(`/portal/rest/leadcapture/lcresources/resources/` + item.id, {
                    method: 'delete',
                    credentials: 'include',
                    headers: {
                        'Content-Type': 'application/json',
                    },
                })
                .then((result) => {
                    if (!result.ok) {
                        throw result;
                    }
                })
                .then((response) => {
                    this.confirmDialog = false;
                    this.initialize();
                    this.displaySusccessMessage('Resource deleted');
                    this.showDetails = false;
                    this.showTable = true;
                })
                .catch((result) => {
                    this.confirmDialog = false;
                    this.initialize();
                    this.displayRequestError(result);
                });
        },

        displaySusccessMessage(message) {
            this.message = message;
            this.alert_type = 'alert-success';
            this.alertIcon = 'uiIconSuccess';
            this.alert = true;
            setTimeout(() => (this.alert = false), 5000);
        },
        displayRequestError(response) {
            const genericError = this.$t('exoplatform.LeadCapture.leadManagement.genericError') || 'An error occurred, please try again later';
            if (response && response.status < 500 && typeof response.text === 'function') {
                response.text().then((body) => {
                    this.displayErrorMessage(body || genericError);
                });
            } else {
                this.displayErrorMessage(genericError);
            }
        },
        displayErrorMessage(message) {
            this.isUpdating = false;
            this.message = message;
            this.alert_type = 'alert-error';
            this.alertIcon = 'uiIconError';
            this.alert = true;
            setTimeout(() => (this.alert = false), 5000);
        },
        getTypeTitle(item) {
           const type =  this.typeList.find(x => x.value === item.type)
           if(type!=null) {return type.title}
           return item.type.value
        }

    }
};
</script>

<style>
#resourcesManagementApp {
    overflow: hidden;
    padding: 10px 20px;
}

select {
    width: auto;
}

#resourcesManagementApp .v-input input {
    margin-bottom: 0;
    border: 0;
    box-shadow: none;
}

#resourcesManagementApp .v-toolbar .v-input {
    margin-left: 18px;
}

#resourcesManagementApp .v-data-table {
 width: 100%;
}
</style>
